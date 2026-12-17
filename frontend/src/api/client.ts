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

async function refresh(): Promise<SessionState> {
  let result: SessionState = 'unavailable'
  let newToken: string | null = null
  try {
    const response = await send('/api/auth/refresh', { method: 'POST', headers: CSRF_HEADER }, null)
    if (response.ok) {
      const body: { accessToken: string } = await response.json()
      newToken = body.accessToken
      result = 'loggedIn'
    } else if (response.status === 401) {
      // Only this type means the login is over. Any other failure (a 401 about:blank from a
      // missing CSRF header, 429, a 502 during a deploy) must not send the user to the login page.
      const problem: { type?: string } = await response.json()
      if (problem.type === '/problems/invalid-refresh-token') {
        result = 'loggedOut'
      }
    }
  } catch {
    // fetch rejects when the network is down or CORS hides the response; a body that is not
    // JSON lands here too. All of them stay 'unavailable'.
  }
  // Applied outside the try, so a listener that throws is not mistaken for a network failure.
  if (result === 'loggedIn') {
    accessToken = newToken
    setSessionState('loggedIn')
  } else if (result === 'loggedOut') {
    accessToken = null
    setSessionState('loggedOut')
  }
  // 'unavailable' keeps the expired token: the next request then gets a 401 and refreshes again
  // once the server is back. Without a token it would never try.
  return result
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
