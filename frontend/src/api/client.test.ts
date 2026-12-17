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
  vi.restoreAllMocks()
})

function jsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status })
}

// What fetch received on its n-th call (0-based).
function sent(n: number): { url: string; init: RequestInit; headers: Headers } {
  const [url, init] = fetchMock.mock.calls[n]
  return { url, init, headers: new Headers(init.headers) }
}

function bearer(init: RequestInit): string | null {
  return new Headers(init.headers).get('Authorization')
}

function callsTo(path: string): number {
  return fetchMock.mock.calls.filter(([url]) => url.endsWith(path)).length
}

async function loginWith(token: string): Promise<void> {
  fetchMock.mockResolvedValueOnce(jsonResponse(200, { accessToken: token }))
  await client.login('a@example.com', 'password123')
}

type FakeServer = { validToken: string; refresh: () => Response | Promise<Response> }

// /api/auth/refresh answers with server.refresh(); every other path answers 200 to
// "Bearer <validToken>" and 401 about:blank to anything else. Read on every call, so a test
// can change the server between requests. Once-values queued on fetchMock still come first.
function fakeServer(server: FakeServer): void {
  fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
    if (url.endsWith('/api/auth/refresh')) {
      // A refresh-retry loop never yields to the timer, so the test timeout cannot stop it:
      // fail the fetch instead, which ends the loop and lets the call-count assertion report it.
      if (callsTo('/api/auth/refresh') > 10) {
        throw new TypeError('refresh called more than 10 times')
      }
      return server.refresh()
    }
    return bearer(init) === `Bearer ${server.validToken}`
      ? jsonResponse(200, {})
      : jsonResponse(401, { type: 'about:blank' })
  })
}

function deferred<T>(): { promise: Promise<T>; resolve: (value: T) => void } {
  let resolve!: (value: T) => void
  const promise = new Promise<T>((r) => {
    resolve = r
  })
  return { promise, resolve }
}

// Lets every pending promise callback run (a timer fires only after all of them).
function settle(): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, 0))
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

describe('apiFetch on 401', () => {
  test('refreshes and retries with the new token when a request with a token gets 401', async () => {
    await loginWith('old')
    fakeServer({ validToken: 'new', refresh: () => jsonResponse(200, { accessToken: 'new' }) })

    const response = await client.apiFetch('/api/urls')

    expect(response.status).toBe(200)
    expect(callsTo('/api/auth/refresh')).toBe(1)
    expect(callsTo('/api/urls')).toBe(2)
  })

  test('does not refresh when the request carried no token', async () => {
    fakeServer({ validToken: 'new', refresh: () => jsonResponse(200, { accessToken: 'new' }) })

    const response = await client.apiFetch('/api/urls')

    expect(response.status).toBe(401)
    expect(callsTo('/api/auth/refresh')).toBe(0)
  })

  test('returns the second 401 to the caller without refreshing again', async () => {
    await loginWith('old')
    fakeServer({ validToken: 'never-valid', refresh: () => jsonResponse(200, { accessToken: 'new' }) })

    const response = await client.apiFetch('/api/urls')

    expect(response.status).toBe(401)
    expect(callsTo('/api/auth/refresh')).toBe(1)
    expect(callsTo('/api/urls')).toBe(2)
  })

  test('shares one refresh between 401s that arrive while it runs', async () => {
    await loginWith('old')
    const refreshAnswer = deferred<Response>()
    fakeServer({ validToken: 'new', refresh: () => refreshAnswer.promise })

    const both = Promise.all([client.apiFetch('/api/urls'), client.apiFetch('/api/urls/abc/stats')])
    await settle() // both 401s are in; the refresh is still unanswered
    refreshAnswer.resolve(jsonResponse(200, { accessToken: 'new' }))
    const [list, stats] = await both

    expect(list.status).toBe(200)
    expect(stats.status).toBe(200)
    expect(callsTo('/api/auth/refresh')).toBe(1)
  })

  test('retries without refreshing when another request refreshed while it was in flight', async () => {
    await loginWith('old')
    fakeServer({ validToken: 'new', refresh: () => jsonResponse(200, { accessToken: 'new' }) })
    const slowAnswer = deferred<Response>()
    fetchMock.mockReturnValueOnce(slowAnswer.promise) // the slow request's first attempt

    const slow = client.apiFetch('/api/slow')
    await client.apiFetch('/api/urls') // 401, refresh, retry: done while /api/slow is still out
    slowAnswer.resolve(jsonResponse(401, { type: 'about:blank' }))

    expect((await slow).status).toBe(200)
    expect(callsTo('/api/auth/refresh')).toBe(1)
  })

  test('refreshes again when the next token expires', async () => {
    await loginWith('t1')
    let issued = 1
    const server: FakeServer = {
      validToken: 't2',
      refresh: () => {
        issued += 1
        server.validToken = `t${issued}`
        return jsonResponse(200, { accessToken: server.validToken })
      },
    }
    fakeServer(server)

    expect((await client.apiFetch('/api/urls')).status).toBe(200) // t1 expired → t2
    server.validToken = 'none' // t2 expires too
    expect((await client.apiFetch('/api/urls')).status).toBe(200) // → t3

    expect(callsTo('/api/auth/refresh')).toBe(2)
  })

  test('clears the token and notifies subscribers when the refresh says the login is over', async () => {
    await loginWith('old')
    const listener = vi.fn()
    client.subscribe(listener)
    fakeServer({
      validToken: 'new',
      refresh: () => jsonResponse(401, { type: '/problems/invalid-refresh-token' }),
    })

    const response = await client.apiFetch('/api/urls')
    await client.apiFetch('/api/urls')

    expect(response.status).toBe(401)
    expect(listener).toHaveBeenCalledTimes(1)
    expect(client.getSessionState()).toBe('loggedOut')
    expect(bearer(fetchMock.mock.lastCall![1])).toBeNull()
    expect(callsTo('/api/auth/refresh')).toBe(1)
  })

  test('keeps the expired token while the refresh is unavailable, and recovers afterwards', async () => {
    await loginWith('old')
    const listener = vi.fn()
    client.subscribe(listener)
    const server: FakeServer = { validToken: 'new', refresh: () => new Response(null, { status: 502 }) }
    fakeServer(server)

    const duringDeploy = await client.apiFetch('/api/urls')
    server.refresh = () => jsonResponse(200, { accessToken: 'new' })
    const afterDeploy = await client.apiFetch('/api/urls')

    expect(duringDeploy.status).toBe(401)
    expect(afterDeploy.status).toBe(200)
    expect(listener).not.toHaveBeenCalled()
    expect(client.getSessionState()).toBe('loggedIn')
  })

  test('login never triggers a refresh, even with a token present', async () => {
    await loginWith('old')
    fakeServer({ validToken: 'new', refresh: () => jsonResponse(200, { accessToken: 'new' }) })
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: '/problems/invalid-credentials' }))

    await expect(client.login('a@example.com', 'wrong-password')).rejects.toThrow()

    expect(callsTo('/api/auth/refresh')).toBe(0)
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

  test('tells subscribers the user is logged in', async () => {
    const listener = vi.fn()
    client.subscribe(listener)

    await loginWith('abc')

    expect(listener).toHaveBeenCalledTimes(1)
    expect(client.getSessionState()).toBe('loggedIn')
  })
})

describe('restoreSession', () => {
  test('is loading until it settles', () => {
    expect(client.getSessionState()).toBe('loading')
  })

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
    expect(client.getSessionState()).toBe('loggedIn')
  })

  test('returns loggedOut on 401 invalid-refresh-token', async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: '/problems/invalid-refresh-token' }))

    expect(await client.restoreSession()).toBe('loggedOut')
    expect(client.getSessionState()).toBe('loggedOut')
  })

  // A 401 about:blank comes from the security filter (e.g. a missing CSRF header): a bug
  // on our side, not the end of the login.
  test('returns unavailable on a 401 of any other type', async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: 'about:blank' }))

    expect(await client.restoreSession()).toBe('unavailable')
    expect(client.getSessionState()).toBe('unavailable')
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

// A second copy of client.ts is a second tab: its own module state, the same fetch, the same
// navigator.locks.
async function openTab(): Promise<typeof import('./client')> {
  vi.resetModules()
  return import('./client')
}

// The browser's cookie jar and the backend's refresh tokens, shared by every tab. Like the
// browser, fetch reads the jar when the request is sent, and the response replaces it before
// fetch resolves. Like the backend, a used token presented again revokes every token of the login.
function rotatingRefreshServer(): { reuses: number } {
  const server = { reuses: 0 }
  let jar = 'r1'
  let issued = 1
  let revoked = false
  const used = new Set<string>()
  fetchMock.mockImplementation(async (url: string) => {
    if (!url.endsWith('/api/auth/refresh')) {
      return jsonResponse(200, {})
    }
    const presented = jar
    await settle() // the backend takes a while; another tab may send in the meantime
    if (used.has(presented)) {
      server.reuses += 1
      revoked = true
    }
    if (revoked) {
      return jsonResponse(401, { type: '/problems/invalid-refresh-token' })
    }
    used.add(presented)
    issued += 1
    jar = `r${issued}`
    return jsonResponse(200, { accessToken: `a${issued}` })
  })
  return server
}

describe('refresh across tabs', () => {
  test('two tabs restoring at once both stay logged in: the second presents the rotated cookie', async () => {
    const server = rotatingRefreshServer()
    const tabA = client
    const tabB = await openTab()

    const results = await Promise.all([tabA.restoreSession(), tabB.restoreSession()])

    expect(results).toEqual(['loggedIn', 'loggedIn'])
    expect(server.reuses).toBe(0)
    expect(callsTo('/api/auth/refresh')).toBe(2)
  })

  test("a tab stops waiting for the lock after 15 seconds and leaves the other tab's refresh running", async () => {
    // Stands in for the 15-second timer, so the test can end the wait itself.
    const waitLimit = new AbortController()
    const timeout = vi.spyOn(AbortSignal, 'timeout').mockReturnValue(waitLimit.signal)
    const slowRefresh = deferred<Response>()
    fetchMock.mockReturnValueOnce(slowRefresh.promise)
    const tabA = client
    const tabB = await openTab()

    const a = tabA.restoreSession()
    await settle() // tab A holds the lock; its refresh is unanswered
    const b = tabB.restoreSession()
    await settle()
    waitLimit.abort(new DOMException('signal timed out', 'TimeoutError'))

    expect(await b).toBe('unavailable')
    slowRefresh.resolve(jsonResponse(200, { accessToken: 'fresh' }))
    expect(await a).toBe('loggedIn')
    expect(callsTo('/api/auth/refresh')).toBe(1)
    expect(timeout).toHaveBeenCalledWith(15_000)
    // The wait limit must never reach the request itself (see client.ts).
    expect(sent(0).init.signal).toBeUndefined()
  })

  test('without navigator.locks it reports unavailable and never refreshes without the lock', async () => {
    vi.stubGlobal('navigator', {})

    expect(await client.restoreSession()).toBe('unavailable')
    expect(fetchMock).not.toHaveBeenCalled()
  })
})

describe('subscribe', () => {
  test('a listener that throws does not turn loggedOut into unavailable', async () => {
    client.subscribe(() => {
      throw new Error('page bug')
    })
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { type: '/problems/invalid-refresh-token' }))

    await expect(client.restoreSession()).rejects.toThrow('page bug')

    expect(client.getSessionState()).toBe('loggedOut')
  })

  test('returns a function that stops the notifications', async () => {
    const listener = vi.fn()
    const unsubscribe = client.subscribe(listener)

    unsubscribe()
    await loginWith('abc')

    expect(listener).not.toHaveBeenCalled()
  })
})
