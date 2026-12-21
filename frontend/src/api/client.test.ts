import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
// Types only: erased at build time, so this loads no copy of client.ts (see below).
import type { ApiError, ApiResult } from "./client";

// client.ts keeps the access token in a module-level variable, and Vitest isolates per file,
// not per test. A fresh import for every test keeps one test's login out of the next one.
// Never import client statically here: that copy is not reset.
let client: typeof import("./client");
let fetchMock: ReturnType<typeof vi.fn>;
// The browser's localStorage, shared by every tab (every copy of client.ts) like the real one.
let storage: Map<string, string>;

const LOGIN_HINT_KEY = "url-shortener:may-be-logged-in";

beforeEach(async () => {
  vi.resetModules();
  client = await import("./client");
  fetchMock = vi.fn();
  vi.stubGlobal("fetch", fetchMock);
  storage = new Map();
  vi.stubGlobal("localStorage", {
    getItem: (key: string) => storage.get(key) ?? null,
    setItem: (key: string, value: string) => storage.set(key, value),
    removeItem: (key: string) => storage.delete(key),
  });
});

// A browser that logged in before this page load: only then does a page load refresh.
function loggedInBefore(): void {
  storage.set(LOGIN_HINT_KEY, "1");
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

function jsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status });
}

// What fetch received on its n-th call (0-based).
function sent(n: number): { url: string; init: RequestInit; headers: Headers } {
  const [url, init] = fetchMock.mock.calls[n];
  return { url, init, headers: new Headers(init.headers) };
}

function bearer(init: RequestInit): string | null {
  return new Headers(init.headers).get("Authorization");
}

function callsTo(path: string): number {
  return fetchMock.mock.calls.filter(([url]) => url.endsWith(path)).length;
}

// The error of a failed result; fails the test when the request succeeded.
function errorOf(result: ApiResult<unknown>): ApiError {
  if (result.ok) {
    throw new Error("expected a failure, got ok");
  }
  return result.error;
}

async function loginWith(token: string): Promise<void> {
  fetchMock.mockResolvedValueOnce(jsonResponse(200, { accessToken: token }));
  await client.login("a@example.com", "password123");
}

type FakeServer = { validToken: string; refresh: () => Response | Promise<Response> };

// /api/auth/refresh answers with server.refresh(); every other path answers 200 to
// "Bearer <validToken>" and 401 about:blank to anything else. Read on every call, so a test
// can change the server between requests. Once-values queued on fetchMock still come first.
function fakeServer(server: FakeServer): void {
  fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
    if (url.endsWith("/api/auth/refresh")) {
      // A refresh-retry loop never yields to the timer, so the test timeout cannot stop it:
      // fail the fetch instead, which ends the loop and lets the call-count assertion report it.
      if (callsTo("/api/auth/refresh") > 10) {
        throw new TypeError("refresh called more than 10 times");
      }
      return server.refresh();
    }
    return bearer(init) === `Bearer ${server.validToken}`
      ? jsonResponse(200, {})
      : jsonResponse(401, { type: "about:blank" });
  });
}

function deferred<T>(): { promise: Promise<T>; resolve: (value: T) => void } {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((r) => {
    resolve = r;
  });
  return { promise, resolve };
}

// Lets every pending promise callback run (a timer fires only after all of them).
function settle(): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, 0));
}

describe("apiFetch", () => {
  test("sends cookies and no Authorization header before login", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(200, {}));

    await client.apiFetch("/api/urls");

    const { url, init, headers } = sent(0);
    expect(url).toBe("http://api.test/api/urls");
    expect(init.credentials).toBe("include");
    expect(headers.has("Authorization")).toBe(false);
  });

  test("keeps the caller's headers and does not let the caller turn off credentials", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(200, {}));

    await client.apiFetch("/api/urls", { headers: { "X-Demo": "yes" }, credentials: "omit" });

    const { init, headers } = sent(0);
    expect(headers.get("X-Demo")).toBe("yes");
    expect(init.credentials).toBe("include");
  });
});

describe("apiFetch results", () => {
  test("returns the parsed body on success", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(201, { shortCode: "abc" }));

    const result = await client.apiFetch("/api/urls", { method: "POST" });

    expect(result).toEqual({ ok: true, data: { shortCode: "abc" } });
  });

  test("returns undefined data for a response without a body (204)", async () => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

    const result = await client.apiFetch("/api/urls/abc", { method: "DELETE" });

    expect(result).toEqual({ ok: true, data: undefined });
  });

  test("turns a problem detail into an http error with the request id", async () => {
    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          type: "/problems/duplicate-alias",
          title: "Duplicate Alias",
          status: 409,
          detail: "Alias already in use",
          instance: "/api/urls",
        }),
        { status: 409, headers: { "X-Request-ID": "req-1" } },
      ),
    );

    const result = await client.apiFetch("/api/urls", { method: "POST" });

    expect(errorOf(result)).toEqual({
      kind: "http",
      status: 409,
      type: "/problems/duplicate-alias",
      title: "Duplicate Alias",
      detail: "Alias already in use",
      requestId: "req-1",
      retryAfterSeconds: null,
      fieldErrors: [],
    });
  });

  test("keeps the field errors of a validation problem, null fields included", async () => {
    fetchMock.mockResolvedValueOnce(
      jsonResponse(400, {
        type: "/problems/validation-error",
        errors: [
          { field: "originalUrl", detail: "must be an http or https URL" },
          { field: null, detail: null },
        ],
      }),
    );

    const error = errorOf(await client.apiFetch("/api/urls", { method: "POST" }));

    expect(error).toMatchObject({
      fieldErrors: [
        { field: "originalUrl", detail: "must be an http or https URL" },
        { field: null, detail: null },
      ],
    });
  });

  test("reads Retry-After on 429 and does not send the request again", async () => {
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ type: "about:blank", title: "Too Many Requests" }), {
        status: 429,
        headers: { "Retry-After": "6" },
      }),
    );

    const error = errorOf(await client.apiFetch("/api/urls", { method: "POST" }));

    expect(error).toMatchObject({ kind: "http", status: 429, retryAfterSeconds: 6 });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  // The anonymous quota has no honest number to give, and the HTTP-date form is never sent.
  test.each([
    ["no Retry-After", {}],
    ["a Retry-After that is a date", { "Retry-After": "Wed, 21 Oct 2026 07:28:00 GMT" }],
  ])("returns null retryAfterSeconds for %s", async (_, headers) => {
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ type: "/problems/anonymous-quota-exhausted" }), {
        status: 429,
        headers,
      }),
    );

    const error = errorOf(await client.apiFetch("/api/urls", { method: "POST" }));

    expect(error).toMatchObject({ retryAfterSeconds: null });
  });

  test("still returns an http error when the error body is not a problem detail", async () => {
    fetchMock.mockResolvedValueOnce(new Response("<html>Bad Gateway</html>", { status: 502 }));

    expect(errorOf(await client.apiFetch("/api/urls"))).toEqual({
      kind: "http",
      status: 502,
      type: "about:blank",
      title: "HTTP 502",
      detail: null,
      requestId: null,
      retryAfterSeconds: null,
      fieldErrors: [],
    });
  });

  test("returns a network error when fetch rejects, and does not send a POST again", async () => {
    fetchMock.mockRejectedValueOnce(new TypeError("Failed to fetch"));

    const result = await client.apiFetch("/api/urls", { method: "POST" });

    expect(result).toEqual({ ok: false, error: { kind: "network" } });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  // After a 201 the link exists even though the page never saw the body.
  test("returns a network error when a success body cannot be read", async () => {
    fetchMock.mockResolvedValueOnce(new Response('{"shortCode": "ab', { status: 201 }));

    const result = await client.apiFetch("/api/urls", { method: "POST" });

    expect(result).toEqual({ ok: false, error: { kind: "network" } });
  });

  test("lets a subscriber that throws during the refresh fail the call, not report network", async () => {
    await loginWith("old");
    client.subscribe(() => {
      throw new Error("page bug");
    });
    fakeServer({
      validToken: "new",
      refresh: () => jsonResponse(401, { type: "/problems/invalid-refresh-token" }),
    });

    await expect(client.apiFetch("/api/urls")).rejects.toThrow("page bug");
  });
});

describe("apiFetch on 401", () => {
  test("refreshes and retries with the new token when a request with a token gets 401", async () => {
    await loginWith("old");
    fakeServer({ validToken: "new", refresh: () => jsonResponse(200, { accessToken: "new" }) });

    const result = await client.apiFetch("/api/urls");

    expect(result.ok).toBe(true);
    expect(callsTo("/api/auth/refresh")).toBe(1);
    expect(callsTo("/api/urls")).toBe(2);
  });

  test("does not refresh when the request carried no token", async () => {
    fakeServer({ validToken: "new", refresh: () => jsonResponse(200, { accessToken: "new" }) });

    const result = await client.apiFetch("/api/urls");

    expect(errorOf(result)).toMatchObject({ kind: "http", status: 401 });
    expect(callsTo("/api/auth/refresh")).toBe(0);
  });

  test("returns the second 401 to the caller without refreshing again", async () => {
    await loginWith("old");
    fakeServer({
      validToken: "never-valid",
      refresh: () => jsonResponse(200, { accessToken: "new" }),
    });

    const result = await client.apiFetch("/api/urls");

    expect(errorOf(result)).toMatchObject({ kind: "http", status: 401 });
    expect(callsTo("/api/auth/refresh")).toBe(1);
    expect(callsTo("/api/urls")).toBe(2);
  });

  test("shares one refresh between 401s that arrive while it runs", async () => {
    await loginWith("old");
    const refreshAnswer = deferred<Response>();
    fakeServer({ validToken: "new", refresh: () => refreshAnswer.promise });

    const both = Promise.all([
      client.apiFetch("/api/urls"),
      client.apiFetch("/api/urls/abc/stats"),
    ]);
    await settle(); // both 401s are in; the refresh is still unanswered
    refreshAnswer.resolve(jsonResponse(200, { accessToken: "new" }));
    const [list, stats] = await both;

    expect(list.ok).toBe(true);
    expect(stats.ok).toBe(true);
    expect(callsTo("/api/auth/refresh")).toBe(1);
  });

  test("retries without refreshing when another request refreshed while it was in flight", async () => {
    await loginWith("old");
    fakeServer({ validToken: "new", refresh: () => jsonResponse(200, { accessToken: "new" }) });
    const slowAnswer = deferred<Response>();
    fetchMock.mockReturnValueOnce(slowAnswer.promise); // the slow request's first attempt

    const slow = client.apiFetch("/api/slow");
    await client.apiFetch("/api/urls"); // 401, refresh, retry: done while /api/slow is still out
    slowAnswer.resolve(jsonResponse(401, { type: "about:blank" }));

    expect((await slow).ok).toBe(true);
    expect(callsTo("/api/auth/refresh")).toBe(1);
  });

  test("reports loggedOut when another request ended the login while it was in flight", async () => {
    await loginWith("old");
    fakeServer({
      validToken: "new",
      refresh: () => jsonResponse(401, { type: "/problems/invalid-refresh-token" }),
    });
    const slowAnswer = deferred<Response>();
    fetchMock.mockReturnValueOnce(slowAnswer.promise); // the slow request's first attempt

    const slow = client.apiFetch("/api/slow");
    await client.apiFetch("/api/urls"); // 401, refresh says loggedOut: token cleared
    slowAnswer.resolve(jsonResponse(401, { type: "about:blank" }));

    expect(errorOf(await slow)).toEqual({ kind: "loggedOut" });
    expect(callsTo("/api/auth/refresh")).toBe(1);
    expect(callsTo("/api/slow")).toBe(1);
  });

  test("refreshes again when the next token expires", async () => {
    await loginWith("t1");
    let issued = 1;
    const server: FakeServer = {
      validToken: "t2",
      refresh: () => {
        issued += 1;
        server.validToken = `t${issued}`;
        return jsonResponse(200, { accessToken: server.validToken });
      },
    };
    fakeServer(server);

    expect((await client.apiFetch("/api/urls")).ok).toBe(true); // t1 expired → t2
    server.validToken = "none"; // t2 expires too
    expect((await client.apiFetch("/api/urls")).ok).toBe(true); // → t3

    expect(callsTo("/api/auth/refresh")).toBe(2);
  });

  test("reports loggedOut, clears the token and notifies when the refresh says the login is over", async () => {
    await loginWith("old");
    const listener = vi.fn();
    client.subscribe(listener);
    fakeServer({
      validToken: "new",
      refresh: () => jsonResponse(401, { type: "/problems/invalid-refresh-token" }),
    });

    const result = await client.apiFetch("/api/urls");
    await client.apiFetch("/api/urls");

    expect(errorOf(result)).toEqual({ kind: "loggedOut" });
    expect(listener).toHaveBeenCalledTimes(1);
    expect(client.getSessionState()).toBe("loggedOut");
    expect(bearer(fetchMock.mock.lastCall![1])).toBeNull();
    expect(callsTo("/api/auth/refresh")).toBe(1);
  });

  test("reports network, keeps the expired token while the refresh is unavailable, then recovers", async () => {
    await loginWith("old");
    const listener = vi.fn();
    client.subscribe(listener);
    const server: FakeServer = {
      validToken: "new",
      refresh: () => new Response(null, { status: 502 }),
    };
    fakeServer(server);

    const duringDeploy = await client.apiFetch("/api/urls");
    server.refresh = () => jsonResponse(200, { accessToken: "new" });
    const afterDeploy = await client.apiFetch("/api/urls");

    expect(errorOf(duringDeploy)).toEqual({ kind: "network" });
    expect(afterDeploy.ok).toBe(true);
    expect(listener).not.toHaveBeenCalled();
    expect(client.getSessionState()).toBe("loggedIn");
  });

  test("login never triggers a refresh, even with a token present", async () => {
    await loginWith("old");
    fakeServer({ validToken: "new", refresh: () => jsonResponse(200, { accessToken: "new" }) });
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: "/problems/invalid-credentials" }));

    const result = await client.login("a@example.com", "wrong-password");

    expect(errorOf(result)).toMatchObject({ kind: "http", type: "/problems/invalid-credentials" });
    expect(callsTo("/api/auth/refresh")).toBe(0);
  });
});

describe("login", () => {
  test("posts the credentials as JSON with the CSRF header", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(200, { accessToken: "abc" }));

    await client.login("a@example.com", "password123");

    const { url, init, headers } = sent(0);
    expect(url).toBe("http://api.test/api/auth/login");
    expect(init.method).toBe("POST");
    expect(init.credentials).toBe("include");
    expect(headers.get("Content-Type")).toBe("application/json");
    expect(headers.has("X-CSRF-Protection")).toBe(true);
    expect(JSON.parse(init.body as string)).toEqual({
      email: "a@example.com",
      password: "password123",
    });
  });

  test("returns ok and stores the access token for later requests", async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse(200, { accessToken: "abc" }))
      .mockResolvedValueOnce(jsonResponse(200, {}));

    const result = await client.login("a@example.com", "password123");
    await client.apiFetch("/api/urls");

    expect(result).toEqual({ ok: true, data: undefined });
    expect(sent(1).headers.get("Authorization")).toBe("Bearer abc");
  });

  test("returns the problem and stores no token when the server answers 401", async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse(401, { type: "/problems/invalid-credentials" }))
      .mockResolvedValueOnce(jsonResponse(200, {}));

    const result = await client.login("a@example.com", "wrong-password");
    await client.apiFetch("/api/urls");

    expect(errorOf(result)).toMatchObject({
      kind: "http",
      status: 401,
      type: "/problems/invalid-credentials",
    });
    expect(sent(1).headers.has("Authorization")).toBe(false);
    expect(client.getSessionState()).toBe("loading");
  });

  test("returns a network error when fetch rejects", async () => {
    fetchMock.mockRejectedValueOnce(new TypeError("Failed to fetch"));

    const result = await client.login("a@example.com", "password123");

    expect(result).toEqual({ ok: false, error: { kind: "network" } });
  });

  test("tells subscribers the user is logged in", async () => {
    const listener = vi.fn();
    client.subscribe(listener);

    await loginWith("abc");

    expect(listener).toHaveBeenCalledTimes(1);
    expect(client.getSessionState()).toBe("loggedIn");
  });
});

describe("restoreSession", () => {
  beforeEach(loggedInBefore);

  test("is loading until it settles", () => {
    expect(client.getSessionState()).toBe("loading");
  });

  test("returns loggedIn on 200 and uses the new access token afterwards", async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse(200, { accessToken: "fresh" }))
      .mockResolvedValueOnce(jsonResponse(200, {}));

    expect(await client.restoreSession()).toBe("loggedIn");
    await client.apiFetch("/api/urls");

    const refresh = sent(0);
    expect(refresh.url).toBe("http://api.test/api/auth/refresh");
    expect(refresh.init.method).toBe("POST");
    expect(refresh.init.credentials).toBe("include");
    expect(refresh.headers.has("X-CSRF-Protection")).toBe(true);
    expect(sent(1).headers.get("Authorization")).toBe("Bearer fresh");
    expect(client.getSessionState()).toBe("loggedIn");
  });

  test("returns loggedOut on 401 invalid-refresh-token", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: "/problems/invalid-refresh-token" }));

    expect(await client.restoreSession()).toBe("loggedOut");
    expect(client.getSessionState()).toBe("loggedOut");
  });

  // A 401 about:blank comes from the security filter (e.g. a missing CSRF header): a bug
  // on our side, not the end of the login.
  test("returns unavailable on a 401 of any other type", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: "about:blank" }));

    expect(await client.restoreSession()).toBe("unavailable");
    expect(client.getSessionState()).toBe("unavailable");
  });

  // A 429 is this address sending too many requests: the login is likely fine, and the page
  // needs Retry-After to say how long to wait.
  test("returns unavailable on 429 and keeps its Retry-After, until a refresh succeeds", async () => {
    fetchMock
      .mockResolvedValueOnce(new Response(null, { status: 429, headers: { "Retry-After": "12" } }))
      .mockResolvedValueOnce(jsonResponse(200, { accessToken: "fresh" }));

    expect(await client.restoreSession()).toBe("unavailable");
    expect(client.getRefreshRateLimit()).toEqual({ retryAfterSeconds: 12 });

    expect(await client.restoreSession()).toBe("loggedIn");
    expect(client.getRefreshRateLimit()).toBeNull();
  });

  test.each([502, 503])(
    "returns unavailable on %i, with no rate limit to report",
    async (status) => {
      fetchMock.mockResolvedValueOnce(new Response(null, { status }));

      expect(await client.restoreSession()).toBe("unavailable");
      expect(client.getRefreshRateLimit()).toBeNull();
    },
  );

  test("returns unavailable when fetch rejects (network down)", async () => {
    fetchMock.mockRejectedValueOnce(new TypeError("Failed to fetch"));

    expect(await client.restoreSession()).toBe("unavailable");
  });
});

// A second copy of client.ts is a second tab: its own module state, the same fetch, the same
// navigator.locks.
async function openTab(): Promise<typeof import("./client")> {
  vi.resetModules();
  return import("./client");
}

// The browser's cookie jar and the backend's refresh tokens, shared by every tab. Like the
// browser, fetch reads the jar when the request is sent, and the response replaces it before
// fetch resolves. Like the backend, a used token presented again revokes every token of the login.
function rotatingRefreshServer(): { reuses: number } {
  const server = { reuses: 0 };
  let jar = "r1";
  let issued = 1;
  let revoked = false;
  const used = new Set<string>();
  fetchMock.mockImplementation(async (url: string) => {
    if (!url.endsWith("/api/auth/refresh")) {
      return jsonResponse(200, {});
    }
    const presented = jar;
    await settle(); // the backend takes a while; another tab may send in the meantime
    if (used.has(presented)) {
      server.reuses += 1;
      revoked = true;
    }
    if (revoked) {
      return jsonResponse(401, { type: "/problems/invalid-refresh-token" });
    }
    used.add(presented);
    issued += 1;
    jar = `r${issued}`;
    return jsonResponse(200, { accessToken: `a${issued}` });
  });
  return server;
}

describe("refresh across tabs", () => {
  beforeEach(loggedInBefore);

  test("two tabs restoring at once both stay logged in: the second presents the rotated cookie", async () => {
    const server = rotatingRefreshServer();
    const tabA = client;
    const tabB = await openTab();

    const results = await Promise.all([tabA.restoreSession(), tabB.restoreSession()]);

    expect(results).toEqual(["loggedIn", "loggedIn"]);
    expect(server.reuses).toBe(0);
    expect(callsTo("/api/auth/refresh")).toBe(2);
  });

  test("a tab stops waiting for the lock after 15 seconds and leaves the other tab's refresh running", async () => {
    // Stands in for the 15-second timer, so the test can end the wait itself.
    const waitLimit = new AbortController();
    const timeout = vi.spyOn(AbortSignal, "timeout").mockReturnValue(waitLimit.signal);
    const slowRefresh = deferred<Response>();
    fetchMock.mockReturnValueOnce(slowRefresh.promise);
    const tabA = client;
    const tabB = await openTab();

    const a = tabA.restoreSession();
    await settle(); // tab A holds the lock; its refresh is unanswered
    const b = tabB.restoreSession();
    await settle();
    waitLimit.abort(new DOMException("signal timed out", "TimeoutError"));

    expect(await b).toBe("unavailable");
    slowRefresh.resolve(jsonResponse(200, { accessToken: "fresh" }));
    expect(await a).toBe("loggedIn");
    expect(callsTo("/api/auth/refresh")).toBe(1);
    expect(timeout).toHaveBeenCalledWith(15_000);
    // The wait limit must never reach the request itself (see client.ts).
    expect(sent(0).init.signal).toBeUndefined();
  });

  test("without navigator.locks it reports unavailable and never refreshes without the lock", async () => {
    vi.stubGlobal("navigator", {});

    expect(await client.restoreSession()).toBe("unavailable");
    expect(fetchMock).not.toHaveBeenCalled();
  });
});

// Every page load used to refresh, and every refresh spends a token of the refresh limit that
// everyone behind one IP address shares: visitors who never logged in used it up.
describe("login hint", () => {
  test("a page load without it does not refresh: never logged in here means logged out", async () => {
    expect(await client.restoreSession()).toBe("loggedOut");

    expect(fetchMock).not.toHaveBeenCalled();
    expect(client.getSessionState()).toBe("loggedOut");
  });

  test("a login sets it, so the next page load refreshes", async () => {
    await loginWith("abc");
    const nextLoad = await openTab();
    fetchMock.mockResolvedValueOnce(jsonResponse(200, { accessToken: "fresh" }));

    expect(await nextLoad.restoreSession()).toBe("loggedIn");
    expect(callsTo("/api/auth/refresh")).toBe(1);
  });

  // Storage cleared by hand, or a login from before the hint existed: the next refresh puts it back.
  test("a successful refresh sets it again", async () => {
    await loginWith("expired");
    storage.clear();
    fakeServer({
      validToken: "fresh",
      refresh: () => jsonResponse(200, { accessToken: "fresh" }),
    });

    await client.apiFetch("/api/urls");

    expect(storage.has(LOGIN_HINT_KEY)).toBe(true);
  });

  test("a refresh that ends the login clears it", async () => {
    loggedInBefore();
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: "/problems/invalid-refresh-token" }));

    await client.restoreSession();

    expect(storage.has(LOGIN_HINT_KEY)).toBe(false);
  });

  test("a refresh that is only unavailable keeps it", async () => {
    loggedInBefore();
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 503 }));

    await client.restoreSession();

    expect(storage.has(LOGIN_HINT_KEY)).toBe(true);
  });

  test("a logout clears it, and a failed logout keeps it", async () => {
    await loginWith("abc");
    fetchMock.mockResolvedValueOnce(jsonResponse(503, { type: "about:blank" }));
    await client.logout();
    expect(storage.has(LOGIN_HINT_KEY)).toBe(true);

    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));
    await client.logout();
    expect(storage.has(LOGIN_HINT_KEY)).toBe(false);
  });

  // Storage that throws (disabled by the browser) must not cost a logged-in user the login.
  test("a page load refreshes when storage cannot be read", async () => {
    vi.stubGlobal("localStorage", {
      getItem: () => {
        throw new DOMException("denied", "SecurityError");
      },
    });
    fetchMock.mockResolvedValueOnce(jsonResponse(200, { accessToken: "fresh" }));

    expect(await client.restoreSession()).toBe("loggedIn");
  });
});

describe("logout", () => {
  test("sends the CSRF header and the cookie without a token, then logs this tab out", async () => {
    await loginWith("abc");
    fetchMock
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(jsonResponse(200, {}));

    const result = await client.logout();
    await client.apiFetch("/api/urls");

    expect(result).toEqual({ ok: true, data: undefined });
    const { url, init, headers } = sent(1);
    expect(url).toBe("http://api.test/api/auth/logout");
    expect(init.method).toBe("POST");
    expect(init.credentials).toBe("include");
    expect(headers.has("X-CSRF-Protection")).toBe(true);
    expect(headers.has("Authorization")).toBe(false);
    expect(client.getSessionState()).toBe("loggedOut");
    expect(sent(2).headers.has("Authorization")).toBe(false);
  });

  // Only the server can remove the HttpOnly cookie: logged out here but not there would log
  // straight back in on the next page load.
  test.each([
    ["the network is down", () => Promise.reject(new TypeError("Failed to fetch")), "network"],
    [
      "the server answers 503",
      () => Promise.resolve(jsonResponse(503, { type: "about:blank" })),
      "http",
    ],
  ])("stays logged in, keeps the token and tells no other tab when %s", async (_, answer, kind) => {
    await loginWith("abc");
    const broadcast = vi.spyOn(BroadcastChannel.prototype, "postMessage");
    fetchMock.mockImplementationOnce(answer).mockResolvedValueOnce(jsonResponse(200, {}));

    const result = await client.logout();
    await client.apiFetch("/api/urls");

    expect(errorOf(result)).toMatchObject({ kind });
    expect(client.getSessionState()).toBe("loggedIn");
    expect(sent(2).headers.get("Authorization")).toBe("Bearer abc");
    expect(broadcast).not.toHaveBeenCalled();
  });

  test("without navigator.locks it reports network, sends nothing and stays logged in", async () => {
    await loginWith("abc");
    vi.stubGlobal("navigator", {});

    expect(errorOf(await client.logout())).toEqual({ kind: "network" });
    expect(callsTo("/api/auth/logout")).toBe(0);
    expect(client.getSessionState()).toBe("loggedIn");
  });

  test("waits for a refresh already running, so its new token is not applied after the logout", async () => {
    await loginWith("old");
    const refreshAnswer = deferred<Response>();
    fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
      if (url.endsWith("/api/auth/refresh")) {
        return refreshAnswer.promise;
      }
      if (url.endsWith("/api/auth/logout")) {
        return new Response(null, { status: 204 });
      }
      return bearer(init) === "Bearer old"
        ? jsonResponse(401, { type: "about:blank" })
        : jsonResponse(200, {});
    });

    const request = client.apiFetch("/api/urls"); // 401, then a refresh that holds the lock
    await settle();
    const loggingOut = client.logout();
    await settle();
    refreshAnswer.resolve(jsonResponse(200, { accessToken: "new" }));
    await Promise.all([request, loggingOut]);
    await client.apiFetch("/api/after");

    expect(client.getSessionState()).toBe("loggedOut");
    expect(bearer(fetchMock.mock.lastCall![1])).toBeNull();
  });

  test("a refresh that starts during the logout waits for it and ends in loggedOut", async () => {
    await loginWith("old");
    const logoutAnswer = deferred<Response>();
    let loggedOut = false;
    fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
      if (url.endsWith("/api/auth/logout")) {
        const response = await logoutAnswer.promise;
        loggedOut = true; // the cookie is cleared and the login revoked
        return response;
      }
      if (url.endsWith("/api/auth/refresh")) {
        return loggedOut
          ? jsonResponse(401, { type: "/problems/invalid-refresh-token" })
          : jsonResponse(200, { accessToken: "new" });
      }
      return bearer(init) === "Bearer new"
        ? jsonResponse(200, {})
        : jsonResponse(401, { type: "about:blank" });
    });

    const loggingOut = client.logout(); // holds the lock, unanswered
    await settle();
    const request = client.apiFetch("/api/urls"); // 401: its refresh must wait for the logout
    await settle();
    logoutAnswer.resolve(new Response(null, { status: 204 }));

    expect((await loggingOut).ok).toBe(true);
    expect(errorOf(await request)).toEqual({ kind: "loggedOut" });
    expect(client.getSessionState()).toBe("loggedOut");
  });

  test("logs out every other tab of this origin", async () => {
    await loginWith("a");
    const tabB = await openTab();
    fetchMock.mockResolvedValueOnce(jsonResponse(200, { accessToken: "b" }));
    await tabB.login("a@example.com", "password123");
    fetchMock
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(jsonResponse(200, {}));

    await client.logout();

    await vi.waitFor(() => expect(tabB.getSessionState()).toBe("loggedOut"));
    await tabB.apiFetch("/api/urls");
    expect(bearer(fetchMock.mock.lastCall![1])).toBeNull();
  });

  test("tells the other tabs even when a subscriber in this tab throws", async () => {
    await loginWith("abc");
    const broadcast = vi.spyOn(BroadcastChannel.prototype, "postMessage");
    client.subscribe(() => {
      throw new Error("page bug");
    });
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

    await expect(client.logout()).rejects.toThrow("page bug");

    expect(broadcast).toHaveBeenCalledWith("loggedOut");
  });
});

describe("subscribe", () => {
  test("a listener that throws does not turn loggedOut into unavailable", async () => {
    loggedInBefore();
    client.subscribe(() => {
      throw new Error("page bug");
    });
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: "/problems/invalid-refresh-token" }));

    await expect(client.restoreSession()).rejects.toThrow("page bug");

    expect(client.getSessionState()).toBe("loggedOut");
  });

  test("returns a function that stops the notifications", async () => {
    const listener = vi.fn();
    const unsubscribe = client.subscribe(listener);

    unsubscribe();
    await loginWith("abc");

    expect(listener).not.toHaveBeenCalled();
  });
});

describe("shortLinkUrl", () => {
  test("puts the code under the API origin, which also serves the redirects", () => {
    expect(client.shortLinkUrl("abc")).toBe("http://api.test/abc");
  });

  test("encodes the code, so it always stays one path segment", () => {
    expect(client.shortLinkUrl("a/b?c")).toBe("http://api.test/a%2Fb%3Fc");
  });
});

describe("getUserEmail", () => {
  // A token as the backend shapes it: base64url header, payload and signature, no padding.
  function jwt(payload: object): string {
    const part = (value: object) => {
      const bytes = new TextEncoder().encode(JSON.stringify(value));
      const base64 = btoa(String.fromCharCode(...bytes));
      return base64.replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
    };
    return `${part({ alg: "HS256" })}.${part(payload)}.signature`;
  }

  test("is null before login", () => {
    expect(client.getUserEmail()).toBeNull();
  });

  test("reads the email from the access token's sub claim", async () => {
    await loginWith(jwt({ sub: "a@example.com", userId: 3 }));

    expect(client.getUserEmail()).toBe("a@example.com");
  });

  test("decodes the claim as UTF-8, so an email with accents survives", async () => {
    await loginWith(jwt({ sub: "café@example.com" }));

    expect(client.getUserEmail()).toBe("café@example.com");
  });

  test.each([
    ["not a JWT at all", "abc"],
    ["a payload that is not base64", "a.!!!.c"],
    ["a payload without sub", jwt({ userId: 3 })],
    ["a sub that is not a string", jwt({ sub: 3 })],
  ])("is null for %s", async (_name, token) => {
    await loginWith(token);

    expect(client.getUserEmail()).toBeNull();
  });

  test("is null again after logout", async () => {
    await loginWith(jwt({ sub: "a@example.com" }));
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

    await client.logout();

    expect(client.getUserEmail()).toBeNull();
  });
});
