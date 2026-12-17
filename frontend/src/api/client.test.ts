import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'

// client.ts keeps the access token in a module-level variable, and Vitest isolates per file,
// not per test. A fresh import for every test keeps one test's login out of the next one.
// Never import client statically here: that copy is not reset.
let client: typeof import('./client')
let fetchMock: ReturnType<typeof vi.fn>

beforeEach(async () => {
  vi.resetModules()
  client = await import('./client')
  fetchMock = vi.fn()
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => {
  vi.unstubAllGlobals()
})

function jsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status })
}

// What fetch received on its n-th call (0-based).
function sent(n: number): { url: string; init: RequestInit; headers: Headers } {
  const [url, init] = fetchMock.mock.calls[n]
  return { url, init, headers: new Headers(init.headers) }
}

describe('apiFetch', () => {
  test('sends cookies and no Authorization header before login', async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(200, {}))

    await client.apiFetch('/api/urls')

    const { url, init, headers } = sent(0)
    expect(url).toBe('http://api.test/api/urls')
    expect(init.credentials).toBe('include')
    expect(headers.has('Authorization')).toBe(false)
  })

  test("keeps the caller's headers and does not let the caller turn off credentials", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(200, {}))

    await client.apiFetch('/api/urls', { headers: { 'X-Demo': 'yes' }, credentials: 'omit' })

    const { init, headers } = sent(0)
    expect(headers.get('X-Demo')).toBe('yes')
    expect(init.credentials).toBe('include')
  })
})

describe('login', () => {
  test('posts the credentials as JSON with the CSRF header', async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(200, { accessToken: 'abc' }))

    await client.login('a@example.com', 'password123')

    const { url, init, headers } = sent(0)
    expect(url).toBe('http://api.test/api/auth/login')
    expect(init.method).toBe('POST')
    expect(init.credentials).toBe('include')
    expect(headers.get('Content-Type')).toBe('application/json')
    expect(headers.has('X-CSRF-Protection')).toBe(true)
    expect(JSON.parse(init.body as string)).toEqual({
      email: 'a@example.com',
      password: 'password123',
    })
  })

  test('stores the access token for later requests', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse(200, { accessToken: 'abc' }))
      .mockResolvedValueOnce(jsonResponse(200, {}))

    await client.login('a@example.com', 'password123')
    await client.apiFetch('/api/urls')

    expect(sent(1).headers.get('Authorization')).toBe('Bearer abc')
  })

  test('throws and stores no token when the server answers 401', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse(401, { type: '/problems/invalid-credentials' }))
      .mockResolvedValueOnce(jsonResponse(200, {}))

    await expect(client.login('a@example.com', 'wrong-password')).rejects.toThrow()
    await client.apiFetch('/api/urls')

    expect(sent(1).headers.has('Authorization')).toBe(false)
  })
})

describe('restoreSession', () => {
  test('returns loggedIn on 200 and uses the new access token afterwards', async () => {
    fetchMock
      .mockResolvedValueOnce(jsonResponse(200, { accessToken: 'fresh' }))
      .mockResolvedValueOnce(jsonResponse(200, {}))

    expect(await client.restoreSession()).toBe('loggedIn')
    await client.apiFetch('/api/urls')

    const refresh = sent(0)
    expect(refresh.url).toBe('http://api.test/api/auth/refresh')
    expect(refresh.init.method).toBe('POST')
    expect(refresh.init.credentials).toBe('include')
    expect(refresh.headers.has('X-CSRF-Protection')).toBe(true)
    expect(sent(1).headers.get('Authorization')).toBe('Bearer fresh')
  })

  test('returns loggedOut on 401 invalid-refresh-token', async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: '/problems/invalid-refresh-token' }))

    expect(await client.restoreSession()).toBe('loggedOut')
  })

  // A 401 about:blank comes from the security filter (e.g. a missing CSRF header): a bug
  // on our side, not the end of the login.
  test('returns unavailable on a 401 of any other type', async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: 'about:blank' }))

    expect(await client.restoreSession()).toBe('unavailable')
  })

  test.each([429, 502, 503])('returns unavailable on %i', async (status) => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status }))

    expect(await client.restoreSession()).toBe('unavailable')
  })

  test('returns unavailable when fetch rejects (network down)', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))

    expect(await client.restoreSession()).toBe('unavailable')
  })
})
