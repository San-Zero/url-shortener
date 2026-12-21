import { useEffect, useState } from "react";
import { Link, Outlet, Route, Routes } from "react-router";
import { getUserEmail, restoreSession } from "./api/client";
import { Button, buttonVariants } from "./components/ui/button";
import { RequireLoggedIn, RequireLoggedOut } from "./features/auth/guards";
import { LoginPage } from "./features/auth/LoginPage";
import { RegisterPage } from "./features/auth/RegisterPage";
import { LOGOUT_TOAST, useLogout } from "./features/auth/useLogout";
import { useSessionState } from "./features/auth/useSessionState";
import { CreatePage } from "./features/links/CreatePage";
import { LinksPage } from "./features/links/LinksPage";
import { ThemeMenu } from "./features/shared/ThemeMenu";
import { SiteFooter } from "./features/shared/SiteFooter";
import { dismissToast } from "./features/shared/toasts";
import { Toasts } from "./features/shared/Toasts";
import { StatsPage } from "./features/stats/StatsPage";

function App() {
  const state = useSessionState();
  // No route renders before the login is known: a guard would otherwise send a logged-in
  // user to the login page for a moment on every page load.
  if (state === "loading") {
    return (
      <main className={MAIN}>
        <p className="text-muted-foreground">Loading…</p>
      </main>
    );
  }
  if (state === "unavailable") {
    return <Unavailable />;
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
  );
}

// Every page's column. Form pages narrow themselves further (FormPage).
const MAIN = "mx-auto w-full max-w-6xl px-4 py-8";
// The navigation links look like ghost buttons; no-underline undoes the base style for links.
const NAV_LINK = buttonVariants({ variant: "ghost", className: "no-underline" });

function Layout() {
  const state = useSessionState();
  const { logOut, sending } = useLogout();

  // "You are still logged in" stops being true once the login ends, here or in another tab.
  useEffect(() => {
    if (state !== "loggedIn") {
      dismissToast(LOGOUT_TOAST);
    }
  }, [state]);
  return (
    <>
      <header className="border-b">
        <nav className="mx-auto flex h-14 max-w-6xl items-center gap-1 px-4">
          <Link
            to="/"
            className="mr-auto text-base font-semibold no-underline hover:text-foreground"
          >
            URL Shortener
          </Link>
          {state === "loggedIn" ? (
            <>
              <UserEmail />
              <Link to="/links" className={NAV_LINK}>
                My links
              </Link>
              <Button type="button" variant="outline" onClick={logOut} disabled={sending}>
                {sending ? "Logging out…" : "Log out"}
              </Button>
            </>
          ) : (
            <>
              <Link to="/login" className={NAV_LINK}>
                Log in
              </Link>
              <Link to="/register" className={buttonVariants({ className: "no-underline" })}>
                Register
              </Link>
            </>
          )}
          <ThemeMenu />
        </nav>
      </header>
      <Toasts />
      <main className={MAIN}>
        <Outlet />
      </main>
      <SiteFooter />
    </>
  );
}

// Who is logged in. Read on every render: a login changes the state, which re-renders this; a
// refresh keeps the same user. Nothing is shown when the token cannot be read.
function UserEmail() {
  const email = getUserEmail();
  if (email === null) {
    return null;
  }
  return (
    <span className="mr-2 max-w-48 truncate text-sm text-muted-foreground" title={email}>
      {email}
    </span>
  );
}

// The refresh at page load got no answer it could use (network down, 5xx, 429): the login may
// still be fine, so this is not the login page.
function Unavailable() {
  const [retrying, setRetrying] = useState(false);
  async function retry() {
    setRetrying(true);
    await restoreSession();
    setRetrying(false);
  }
  // The footer too: someone reporting a link may arrive while the API is down.
  return (
    <>
      {/* Its own width: two max-w classes on one element would depend on the order Tailwind emits them. */}
      <main className="mx-auto grid w-full max-w-md gap-4 px-4 py-8">
        <h1>Can't reach the server</h1>
        <p className="text-muted-foreground">
          This is a problem on our side, not something you did. Please try again in a moment.
        </p>
        <Button type="button" className="w-fit" onClick={retry} disabled={retrying}>
          {retrying ? "Trying…" : "Try again"}
        </Button>
      </main>
      <SiteFooter />
    </>
  );
}

function NotFound() {
  return (
    <div className="grid gap-4">
      <h1>Page not found</h1>
      <p>
        <Link to="/">Create a short link</Link>
      </p>
    </div>
  );
}

export default App;
