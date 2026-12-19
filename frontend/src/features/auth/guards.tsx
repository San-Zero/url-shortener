import type { ReactNode } from "react";
import { Navigate, useLocation, type Location } from "react-router";
import { useSessionState } from "./useSessionState";

// Where a logged-out visitor was going. It lives in history.state, never in the URL: a URL
// parameter could be set by anyone and send the user to another site after login.
type FromState = { from?: Location };

// Pages never navigate after a login or logout themselves: these guards follow the login
// state, which also changes without the page knowing (a logout in another tab, a refresh that
// finds the login over). replace keeps the page they leave out of the history, or Back would
// return to it and be redirected again.
export function RequireLoggedIn({ children }: { children: ReactNode }) {
  const state = useSessionState();
  const location = useLocation();
  if (state !== "loggedIn") {
    const fromState: FromState = { from: location };
    return <Navigate to="/login" replace state={fromState} />;
  }
  return children;
}

export function RequireLoggedOut({ children }: { children: ReactNode }) {
  const state = useSessionState();
  const location = useLocation();
  if (state === "loggedIn") {
    const from = (location.state as FromState | null)?.from;
    return <Navigate to={from ?? "/links"} replace />;
  }
  return children;
}
