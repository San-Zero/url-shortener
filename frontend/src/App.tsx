import { useState } from 'react'
import { Link, Outlet, Route, Routes } from 'react-router'
import { restoreSession } from './api/client'
import { RequireLoggedIn, RequireLoggedOut } from './features/auth/guards'
import { LoginPage } from './features/auth/LoginPage'
import { RegisterPage } from './features/auth/RegisterPage'
import { useLogout } from './features/auth/useLogout'
import { useSessionState } from './features/auth/useSessionState'
import { CreatePage } from './features/links/CreatePage'
import { LinksPage } from './features/links/LinksPage'
import { StatsPage } from './features/stats/StatsPage'

function App() {
  const state = useSessionState()
  // No route renders before the login is known: a guard would otherwise send a logged-in
  // user to the login page for a moment on every page load.
  if (state === 'loading') {
    return (
      <main>
        <p>Loading…</p>
      </main>
    )
  }
  if (state === 'unavailable') {
    return <Unavailable />
  }
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<CreatePage />} />
        <Route
          path="login"
          element={
            <RequireLoggedOut>
              <LoginPage />
            </RequireLoggedOut>
          }
        />
        <Route
          path="register"
          element={
            <RequireLoggedOut>
              <RegisterPage />
            </RequireLoggedOut>
          }
        />
        <Route
          path="links"
          element={
            <RequireLoggedIn>
              <LinksPage />
            </RequireLoggedIn>
          }
        />
        <Route
          path="links/:code/stats"
          element={
            <RequireLoggedIn>
              <StatsPage />
            </RequireLoggedIn>
          }
        />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}

function Layout() {
  const state = useSessionState()
  const { logOut, sending, failed } = useLogout()
  return (
    <>
      <header>
        <nav>
          <Link to="/">URL Shortener</Link>
          {state === 'loggedIn' ? (
            <>
              <Link to="/links">My links</Link>
              <button type="button" onClick={logOut} disabled={sending}>
                {sending ? 'Logging out…' : 'Log out'}
              </button>
            </>
          ) : (
            <>
              <Link to="/login">Log in</Link>
              <Link to="/register">Register</Link>
            </>
          )}
        </nav>
        {/* Only while still logged in: a logout in another tab after this failure makes it untrue. */}
        {failed && state === 'loggedIn' && (
          <p role="alert" className="form-error">
            This is a problem on our side, not something you did. You are still logged in: please
            try logging out again in a moment.
          </p>
        )}
      </header>
      <main>
        <Outlet />
      </main>
    </>
  )
}

// The refresh at page load got no answer it could use (network down, 5xx, 429): the login may
// still be fine, so this is not the login page.
function Unavailable() {
  const [retrying, setRetrying] = useState(false)
  async function retry() {
    setRetrying(true)
    await restoreSession()
    setRetrying(false)
  }
  return (
    <main>
      <h1>Can't reach the server</h1>
      <p>This is a problem on our side, not something you did. Please try again in a moment.</p>
      <button type="button" onClick={retry} disabled={retrying}>
        {retrying ? 'Trying…' : 'Try again'}
      </button>
    </main>
  )
}

function NotFound() {
  return (
    <>
      <h1>Page not found</h1>
      <p>
        <Link to="/">Create a short link</Link>
      </p>
    </>
  )
}

export default App
