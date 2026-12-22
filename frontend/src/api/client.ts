// The access token lives only in this module: never in storage (an XSS could read it),
// never exported (every read and write goes through the functions below).
let accessToken: string | null = null;

export type SessionState = "loggedIn" | "loggedOut" | "unavailable";
// 'loading' only until the first restoreSession() settles.
export type SessionSnapshot = SessionState | "loading";

let sessionState: SessionSnapshot = "loading";
const listeners = new Set<() => void>();

// The refresh in progress, shared by every 401 that arrives while it runs (see refreshOnce).
let refreshing: Promise<SessionState> | null = null;

// Set when the last refresh got a 429: the server is fine, this address sent too many requests.
// retryAfterSeconds counts from the moment the 429 arrived.
export type RefreshRateLimit = { retryAfterSeconds: number | null };
let refreshRateLimit: RefreshRateLimit | null = null;

// What a request gives back: the body on success, or what went wrong. A failure is returned,
// never thrown, so TypeScript refuses to read data before the caller has checked ok.
export type ApiResult<T> = { ok: true; data: T } | { ok: false; error: ApiError };

// 'network': no usable response reached the page (network down, nginx or Cloudflare answered
//   without CORS headers, or the refresh is unavailable). The outcome is unknown: a POST may
//   have succeeded, so it is never sent again here.
// 'loggedOut': the login is over. subscribe() has already been told; the page shows nothing.
export type ApiError = { kind: "network" } | { kind: "loggedOut" } | HttpError;

export type HttpError = {
  kind: "http";
  status: number;
  // The problem type (/problems/...) is what to branch on; about:blank when the body had none.
  type: string;
  title: string;
  detail: string | null;
  // null when the response did not come from the app, or CORS did not expose the header.
  requestId: string | null;
  // Seconds from Retry-After (429). Never waited for here: the page shows it and the user retries.
  retryAfterSeconds: number | null;
  // The errors of a /problems/validation-error, empty otherwise.
  fieldErrors: FieldError[];
};

export type FieldError = { field: string | null; detail: string | null };

const NETWORK_FAILURE: ApiResult<never> = { ok: false, error: { kind: "network" } };

const API_BASE_URL: string = import.meta.env.VITE_API_BASE_URL;

// Redirects are served from the same origin as the API (GET /{code} on url.sanzero.me), so this
// holds only while they share a host. B-28 moves the full short URL into the API's responses.
export function shortLinkUrl(code: string): string {
  return `${API_BASE_URL}/${encodeURIComponent(code)}`;
}

// The backend checks only that this header is present, on login, refresh and logout:
// a cross-site form cannot send it, and fetch with it needs a CORS preflight.
const CSRF_HEADER = { "X-CSRF-Protection": "1" };

// Every tab of this origin queues on this one lock name (see refresh).
const REFRESH_LOCK = "url-shortener:refresh";
// How long a tab waits for another tab's refresh before it gives up with 'unavailable'.
const REFRESH_LOCK_WAIT_MS = 15_000;

// Not a secret: whether this browser may hold a refresh cookie, which JavaScript cannot see
// (HttpOnly). A page load refreshes only when it is set: every refresh spends a token of the
// refresh limit, which everyone behind the same IP address shares (an office, a mobile network),
// so visitors who never logged in would use it up for the users who did.
const LOGIN_HINT_KEY = "url-shortener:may-be-logged-in";

function rememberLogin(): void {
  try {
    localStorage.setItem(LOGIN_HINT_KEY, "1");
  } catch {
    // Storage refused (disabled, full): the next page load shows the user logged out.
  }
}

function forgetLogin(): void {
  try {
    localStorage.removeItem(LOGIN_HINT_KEY);
  } catch {
    // Nothing to forget if storage cannot be used.
  }
}

// Unreadable storage counts as "may be logged in": one refresh too many is harmless, a login
// that is never restored is not.
function mayBeLoggedIn(): boolean {
  try {
    return localStorage.getItem(LOGIN_HINT_KEY) !== null;
  } catch {
    return true;
  }
}

// Every tab of this origin listens here, so a logout in one tab logs out all of them at once
// instead of leaving each with an access token that works for up to 15 more minutes. Only
// 'loggedOut' is ever sent: receiving it twice, or late, changes nothing.
const sessionChannel = new BroadcastChannel("url-shortener:session");
sessionChannel.onmessage = (event: MessageEvent) => {
  if (event.data === "loggedOut") {
    accessToken = null;
    setSessionState("loggedOut");
  }
};

// The shape React's useSyncExternalStore(subscribe, getSnapshot) expects, so pages can
// follow the login state without this module importing react.
export function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function getSessionState(): SessionSnapshot {
  return sessionState;
}

function setSessionState(next: SessionSnapshot): void {
  if (next === sessionState) {
    return;
  }
  sessionState = next;
  for (const listener of listeners) {
    listener();
  }
}

// Every request goes out through here. login, refresh and logout never go through
// sendWithRefresh: they must never get its refresh-and-retry (a refresh that refreshes on its
// own 401 never ends).
function send(
  path: string,
  init: RequestInit | undefined,
  token: string | null,
): Promise<Response> {
  const headers = new Headers(init?.headers);
  // No token means no header at all: "Bearer null" is an invalid token (401), not anonymous.
  if (token !== null) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  // credentials comes after ...init so no caller can change it: without 'include' the browser
  // silently drops the refresh cookie a cross-origin response sets, and the next reload logs out.
  return fetch(`${API_BASE_URL}${path}`, { ...init, headers, credentials: "include" });
}

// fetch rejects when no response reached the page; that becomes a 'network' error here, so a
// rejection from anywhere else (a subscriber that throws during a refresh) is not mistaken for one.
async function trySend(
  path: string,
  init: RequestInit | undefined,
  token: string | null,
): Promise<Response | ApiError> {
  try {
    return await send(path, init, token);
  } catch {
    return { kind: "network" };
  }
}

// A retry sends init again, so its body must be a string (or absent), never a stream.
// The body of a 2xx is trusted to match T: it comes from our backend and nothing checks it here.
export async function apiFetch<T>(path: string, init?: RequestInit): Promise<ApiResult<T>> {
  const outcome = await sendWithRefresh(path, init);
  if (outcome instanceof Response) {
    return toResult<T>(outcome);
  }
  return { ok: false, error: outcome };
}

async function sendWithRefresh(
  path: string,
  init: RequestInit | undefined,
): Promise<Response | ApiError> {
  const sentToken = accessToken;
  const response = await trySend(path, init, sentToken);
  // Only a request that carried a token can be fixed by a refresh: a 401 without one means
  // "not logged in", and the backend has no other reason to reject a token than invalid or expired.
  if (!(response instanceof Response) || response.status !== 401 || sentToken === null) {
    return response;
  }
  // Another request refreshed while this one was in flight: retry with its token, no second refresh.
  if (accessToken !== sentToken) {
    return accessToken === null ? { kind: "loggedOut" } : trySend(path, init, accessToken);
  }
  const result = await refreshOnce();
  if (result === "loggedOut") {
    return { kind: "loggedOut" };
  }
  if (result === "unavailable") {
    // The server is down or another tab's refresh is stuck: the login itself may still be fine.
    return { kind: "network" };
  }
  // At most one refresh and one retry: a fresh token rejected again is not an expiry problem.
  return trySend(path, init, accessToken);
}

async function toResult<T>(response: Response): Promise<ApiResult<T>> {
  if (!response.ok) {
    return { ok: false, error: await toHttpError(response) };
  }
  try {
    const text = await response.text();
    // A 204 (DELETE, logout) has no body.
    return { ok: true, data: (text === "" ? undefined : JSON.parse(text)) as T };
  } catch {
    // The connection dropped mid-body, or the body is not JSON. The request itself succeeded
    // (after a 201 the link exists), so the page must treat it like a fetch that rejected.
    return NETWORK_FAILURE;
  }
}

async function toHttpError(response: Response): Promise<HttpError> {
  const problem = await readProblem(response);
  return {
    kind: "http",
    status: response.status,
    // RFC 9457: a problem without a type is about:blank.
    type: stringOrNull(problem.type) ?? "about:blank",
    title: stringOrNull(problem.title) ?? `HTTP ${response.status}`,
    detail: stringOrNull(problem.detail),
    requestId: response.headers.get("X-Request-ID"),
    retryAfterSeconds: parseRetryAfter(response.headers.get("Retry-After")),
    fieldErrors: parseFieldErrors(problem.errors),
  };
}

// Every error the app writes is a problem detail; anything else (a body that is not JSON, or
// one cut off mid-way) still has a status, so it becomes an error without the problem's fields.
async function readProblem(response: Response): Promise<Record<string, unknown>> {
  try {
    const body: unknown = await response.json();
    return typeof body === "object" && body !== null ? (body as Record<string, unknown>) : {};
  } catch {
    return {};
  }
}

function stringOrNull(value: unknown): string | null {
  return typeof value === "string" ? value : null;
}

// Only the delay-seconds form: the backend never sends the HTTP-date form, and a value it
// cannot read is better shown as "try again later" than as a wrong countdown.
function parseRetryAfter(value: string | null): number | null {
  return value !== null && /^\d+$/.test(value) ? Number(value) : null;
}

function parseFieldErrors(value: unknown): FieldError[] {
  if (!Array.isArray(value)) {
    return [];
  }
  return value
    .filter((item): item is Record<string, unknown> => typeof item === "object" && item !== null)
    .map((item) => ({ field: stringOrNull(item.field), detail: stringOrNull(item.detail) }));
}

export async function login(email: string, password: string): Promise<ApiResult<void>> {
  const response = await trySend(
    "/api/auth/login",
    {
      method: "POST",
      headers: { "Content-Type": "application/json", ...CSRF_HEADER },
      body: JSON.stringify({ email, password }),
    },
    null,
  );
  if (!(response instanceof Response)) {
    return { ok: false, error: response };
  }
  const result = await toResult<{ accessToken: string }>(response);
  if (!result.ok) {
    return result;
  }
  accessToken = result.data.accessToken;
  rememberLogin();
  setSessionState("loggedIn");
  return { ok: true, data: undefined };
}

// The email of the logged-in user, for display: the backend puts it in the access token's sub
// claim (JwtTokenProvider). The signature is not checked here, and an access token is meant to be
// opaque to clients (RFC 6749 §1.4), so this leans on our own backend's format: if sub ever means
// something else, the page shows the wrong text, nothing more. B-32 replaces it with an endpoint.
// null when logged out or when the token cannot be read.
export function getUserEmail(): string | null {
  return accessToken === null ? null : readSubject(accessToken);
}

function readSubject(token: string): string | null {
  const payload = token.split(".")[1];
  if (payload === undefined) {
    return null;
  }
  try {
    // base64url without padding; atob accepts missing padding. The bytes are UTF-8 (an email
    // may hold any Unicode letter), so they are decoded as such rather than read as Latin-1.
    const bytes = Uint8Array.from(atob(payload.replace(/-/g, "+").replace(/_/g, "/")), (c) =>
      c.charCodeAt(0),
    );
    const claims: unknown = JSON.parse(new TextDecoder().decode(bytes));
    const sub =
      typeof claims === "object" && claims !== null ? (claims as { sub?: unknown }).sub : undefined;
    return typeof sub === "string" ? sub : null;
  } catch {
    return null;
  }
}

// Logs out on the server first: the refresh cookie is HttpOnly, so only the server's Set-Cookie
// removes it, and only the server can revoke the login. On any failure this tab stays logged in
// and the caller gets the error: clearing only the access token would look logged out, and the
// next page load would log straight back in with the cookie.
export async function logout(): Promise<ApiResult<void>> {
  let response: Response | ApiError;
  try {
    // The refresh lock. A refresh already running finishes first, and its token is cleared below
    // (only after this request's response, so always after that refresh applied it). A refresh
    // that starts meanwhile, in any tab, waits and then presents the cleared cookie: 'loggedOut'.
    response = await navigator.locks.request(
      REFRESH_LOCK,
      { signal: AbortSignal.timeout(REFRESH_LOCK_WAIT_MS) },
      () => trySend("/api/auth/logout", { method: "POST", headers: CSRF_HEADER }, null),
    );
  } catch {
    // The wait for the lock ran out, or navigator.locks is missing: nothing was sent.
    return NETWORK_FAILURE;
  }
  if (!(response instanceof Response)) {
    return { ok: false, error: response };
  }
  const result = await toResult<void>(response);
  if (!result.ok) {
    return result;
  }
  accessToken = null;
  forgetLogin();
  // Before setSessionState: a subscriber that throws must not keep the other tabs logged in.
  sessionChannel.postMessage("loggedOut");
  setSessionState("loggedOut");
  return result;
}

// Single-flight: two refreshes at once would present the same cookie, the backend would see
// the second as a reused token and revoke the whole login.
function refreshOnce(): Promise<SessionState> {
  if (refreshing === null) {
    // Cleared once settled, or every later expiry would get this old result without refreshing.
    refreshing = refresh().finally(() => {
      refreshing = null;
    });
  }
  return refreshing;
}

type RefreshOutcome = {
  result: SessionState;
  token: string | null;
  // Only for a 429: how long the server asked to wait.
  rateLimit: RefreshRateLimit | null;
};

// The refresh cookie is shared by every tab and rotated by every refresh. Two tabs presenting
// it at once would look like a reused token and revoke the whole login, so each refresh runs
// alone under a lock all tabs share. A tab that gets the lock after another tab refreshed still
// refreshes: the browser attaches the cookie when the request is sent, so it presents the new one.
async function refresh(): Promise<SessionState> {
  let outcome: RefreshOutcome = { result: "unavailable", token: null, rateLimit: null };
  try {
    // The signal limits only the wait for the lock. A request already sent is never aborted:
    // the server may have rotated the cookie by then, and an aborted response leaves the used
    // cookie in the browser, which the next refresh would present as a reuse.
    outcome = await navigator.locks.request(
      REFRESH_LOCK,
      { signal: AbortSignal.timeout(REFRESH_LOCK_WAIT_MS) },
      callRefreshEndpoint,
    );
  } catch {
    // The wait for the lock ran out, fetch rejected (network down, or CORS hid the response),
    // or the body was not JSON: all stay 'unavailable'. A missing navigator.locks (outside a
    // secure context) lands here too, on purpose: refreshing without the lock is not a fallback.
  }
  // Applied outside the try, so a listener that throws is not mistaken for a network failure.
  // Before setSessionState, so a page re-rendered by it reads this refresh's 429, not the last one's.
  refreshRateLimit = outcome.rateLimit;
  if (outcome.result === "loggedIn") {
    accessToken = outcome.token;
    rememberLogin();
    setSessionState("loggedIn");
  } else if (outcome.result === "loggedOut") {
    accessToken = null;
    forgetLogin();
    setSessionState("loggedOut");
  }
  // 'unavailable' keeps the expired token: the next request then gets a 401 and refreshes again
  // once the server is back. Without a token it would never try.
  return outcome.result;
}

// Runs while holding the lock, which is released when this settles: after the response, and
// with it the rotated cookie (Set-Cookie is stored before fetch resolves), has been handled.
async function callRefreshEndpoint(): Promise<RefreshOutcome> {
  const response = await send("/api/auth/refresh", { method: "POST", headers: CSRF_HEADER }, null);
  if (response.ok) {
    const body: { accessToken: string } = await response.json();
    return { result: "loggedIn", token: body.accessToken, rateLimit: null };
  }
  if (response.status === 429) {
    const retryAfterSeconds = parseRetryAfter(response.headers.get("Retry-After"));
    return { result: "unavailable", token: null, rateLimit: { retryAfterSeconds } };
  }
  if (response.status === 401) {
    // Only this type means the login is over. Any other failure (a 401 about:blank from a
    // missing CSRF header, 429, a 502 during a deploy) must not send the user to the login page.
    const problem: { type?: string } = await response.json();
    if (problem.type === "/problems/invalid-refresh-token") {
      return { result: "loggedOut", token: null, rateLimit: null };
    }
  }
  return { result: "unavailable", token: null, rateLimit: null };
}

// On every full page load the token is gone (module state does not survive a reload);
// only the refresh cookie is left, and only a browser that logged in can have one.
export async function restoreSession(): Promise<SessionState> {
  if (!mayBeLoggedIn()) {
    setSessionState("loggedOut");
    return "loggedOut";
  }
  const result = await refreshOnce();
  if (result === "unavailable") {
    setSessionState("unavailable");
  }
  return result;
}

// Why the last refresh was unavailable, when the reason was a 429; null for any other reason.
export function getRefreshRateLimit(): RefreshRateLimit | null {
  return refreshRateLimit;
}
