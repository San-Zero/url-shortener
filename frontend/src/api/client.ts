// The access token lives only in this module: never in storage (an XSS could read it),
// never exported (every read and write goes through the functions below).
let accessToken: string | null = null

export type SessionState = 'loggedIn' | 'loggedOut' | 'unavailable'
// 'loading' only until the first restoreSession() settles.
export type SessionSnapshot = SessionState | 'loading'

let sessionState: SessionSnapshot = 'loading'
const listeners = new Set<() => void>()

// The refresh in progress, shared by every 401 that arrives while it runs (see refreshOnce).
let refreshing: Promise<SessionState> | null = null

const API_BASE_URL: string = import.meta.env.VITE_API_BASE_URL

// The backend checks only that this header is present, on login, refresh and logout:
// a cross-site form cannot send it, and fetch with it needs a CORS preflight.
const CSRF_HEADER = { 'X-CSRF-Protection': '1' }

// Every tab of this origin queues on this one lock name (see refresh).
const REFRESH_LOCK = 'url-shortener:refresh'
// How long a tab waits for another tab's refresh before it gives up with 'unavailable'.
const REFRESH_LOCK_WAIT_MS = 15_000

// The shape React's useSyncExternalStore(subscribe, getSnapshot) expects, so pages can
// follow the login state without this module importing react.
export function subscribe(listener: () => void): () => void {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

export function getSessionState(): SessionSnapshot {
  return sessionState
}

function setSessionState(next: SessionSnapshot): void {
  if (next === sessionState) {
    return
  }
  sessionState = next
  for (const listener of listeners) {
    listener()
  }
}

// Every request goes out through here. login and refresh call it directly: they must never
// get apiFetch's refresh-and-retry (a refresh that refreshes on its own 401 never ends).
function send(path: string, init: RequestInit | undefined, token: string | null): Promise<Response> {
  const headers = new Headers(init?.headers)
  // No token means no header at all: "Bearer null" is an invalid token (401), not anonymous.
  if (token !== null) {
    headers.set('Authorization', `Bearer ${token}`)
  }
  // credentials comes after ...init so no caller can change it: without 'include' the browser
  // silently drops the refresh cookie a cross-origin response sets, and the next reload logs out.
  return fetch(`${API_BASE_URL}${path}`, { ...init, headers, credentials: 'include' })
}

// A retry sends init again, so its body must be a string (or absent), never a stream.
export async function apiFetch(path: string, init?: RequestInit): Promise<Response> {
  const sentToken = accessToken
  const response = await send(path, init, sentToken)
  // Only a request that carried a token can be fixed by a refresh: a 401 without one means
  // "not logged in", and the backend has no other reason to reject a token than invalid or expired.
  if (response.status !== 401 || sentToken === null) {
    return response
  }
  // Another request refreshed while this one was in flight: retry with its token, no second refresh.
  if (accessToken !== sentToken) {
    return accessToken === null ? response : send(path, init, accessToken)
  }
  if ((await refreshOnce()) !== 'loggedIn') {
    return response
  }
  // At most one refresh and one retry: a fresh token rejected again is not an expiry problem.
  return send(path, init, accessToken)
}

export async function login(email: string, password: string): Promise<void> {
  const response = await send(
    '/api/auth/login',
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...CSRF_HEADER },
      body: JSON.stringify({ email, password }),
    },
    null,
  )
  if (!response.ok) {
    // TODO: turn the problem type into an error the page can show.
    throw new Error(`login failed: ${response.status}`)
  }
  const body: { accessToken: string } = await response.json()
  accessToken = body.accessToken
  setSessionState('loggedIn')
}

// Single-flight: two refreshes at once would present the same cookie, the backend would see
// the second as a reused token and revoke the whole login.
function refreshOnce(): Promise<SessionState> {
  if (refreshing === null) {
    // Cleared once settled, or every later expiry would get this old result without refreshing.
    refreshing = refresh().finally(() => {
      refreshing = null
    })
  }
  return refreshing
}

type RefreshOutcome = { result: SessionState; token: string | null }

// The refresh cookie is shared by every tab and rotated by every refresh. Two tabs presenting
// it at once would look like a reused token and revoke the whole login, so each refresh runs
// alone under a lock all tabs share. A tab that gets the lock after another tab refreshed still
// refreshes: the browser attaches the cookie when the request is sent, so it presents the new one.
async function refresh(): Promise<SessionState> {
  let outcome: RefreshOutcome = { result: 'unavailable', token: null }
  try {
    // The signal limits only the wait for the lock. A request already sent is never aborted:
    // the server may have rotated the cookie by then, and an aborted response leaves the used
    // cookie in the browser, which the next refresh would present as a reuse.
    outcome = await navigator.locks.request(
      REFRESH_LOCK,
      { signal: AbortSignal.timeout(REFRESH_LOCK_WAIT_MS) },
      callRefreshEndpoint,
    )
  } catch {
    // The wait for the lock ran out, fetch rejected (network down, or CORS hid the response),
    // or the body was not JSON: all stay 'unavailable'. A missing navigator.locks (outside a
    // secure context) lands here too, on purpose: refreshing without the lock is not a fallback.
  }
  // Applied outside the try, so a listener that throws is not mistaken for a network failure.
  if (outcome.result === 'loggedIn') {
    accessToken = outcome.token
    setSessionState('loggedIn')
  } else if (outcome.result === 'loggedOut') {
    accessToken = null
    setSessionState('loggedOut')
  }
  // 'unavailable' keeps the expired token: the next request then gets a 401 and refreshes again
  // once the server is back. Without a token it would never try.
  return outcome.result
}

// Runs while holding the lock, which is released when this settles: after the response, and
// with it the rotated cookie (Set-Cookie is stored before fetch resolves), has been handled.
async function callRefreshEndpoint(): Promise<RefreshOutcome> {
  const response = await send('/api/auth/refresh', { method: 'POST', headers: CSRF_HEADER }, null)
  if (response.ok) {
    const body: { accessToken: string } = await response.json()
    return { result: 'loggedIn', token: body.accessToken }
  }
  if (response.status === 401) {
    // Only this type means the login is over. Any other failure (a 401 about:blank from a
    // missing CSRF header, 429, a 502 during a deploy) must not send the user to the login page.
    const problem: { type?: string } = await response.json()
    if (problem.type === '/problems/invalid-refresh-token') {
      return { result: 'loggedOut', token: null }
    }
  }
  return { result: 'unavailable', token: null }
}

// On every full page load the token is gone (module state does not survive a reload);
// only the refresh cookie is left.
export async function restoreSession(): Promise<SessionState> {
  const result = await refreshOnce()
  if (result === 'unavailable') {
    setSessionState('unavailable')
  }
  return result
}
