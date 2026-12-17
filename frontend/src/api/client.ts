// The access token lives only in this module: never in storage (an XSS could read it),
// never exported (every read and write goes through the functions below).
let accessToken: string | null = null

export type SessionState = 'loggedIn' | 'loggedOut' | 'unavailable'

const API_BASE_URL: string = import.meta.env.VITE_API_BASE_URL

// The backend checks only that this header is present, on login, refresh and logout:
// a cross-site form cannot send it, and fetch with it needs a CORS preflight.
const CSRF_HEADER = { 'X-CSRF-Protection': '1' }

export async function apiFetch(path: string, init?: RequestInit): Promise<Response> {
  const headers = new Headers(init?.headers)
  // No token means no header at all: "Bearer null" is an invalid token (401), not anonymous.
  if (accessToken !== null) {
    headers.set('Authorization', `Bearer ${accessToken}`)
  }
  // credentials comes after ...init so no caller can change it: without 'include' the browser
  // silently drops the refresh cookie a cross-origin response sets, and the next reload logs out.
  return fetch(`${API_BASE_URL}${path}`, { ...init, headers, credentials: 'include' })
}

export async function login(email: string, password: string): Promise<void> {
  const response = await apiFetch('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...CSRF_HEADER },
    body: JSON.stringify({ email, password }),
  })
  if (!response.ok) {
    // TODO: turn the problem type into an error the page can show.
    throw new Error(`login failed: ${response.status}`)
  }
  const body: { accessToken: string } = await response.json()
  accessToken = body.accessToken
}

async function refresh(): Promise<SessionState> {
  try {
    const response = await apiFetch('/api/auth/refresh', {
      method: 'POST',
      headers: CSRF_HEADER,
    })
    if (response.ok) {
      const body: { accessToken: string } = await response.json()
      accessToken = body.accessToken
      return 'loggedIn'
    }
    // Only this type means the login is over. Any other failure (a 401 about:blank from a
    // missing CSRF header, 429, a 502 during a deploy) must not send the user to the login page.
    if (response.status === 401) {
      const problem: { type?: string } = await response.json()
      if (problem.type === '/problems/invalid-refresh-token') {
        return 'loggedOut'
      }
    }
    return 'unavailable'
  } catch {
    // fetch rejects when the network is down or CORS hides the response.
    return 'unavailable'
  }
}

// On every full page load the token is gone (module state does not survive a reload);
// only the refresh cookie is left.
export async function restoreSession(): Promise<SessionState> {
  return refresh()
}
