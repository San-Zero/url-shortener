import { useSyncExternalStore } from "react";
import { getSessionState, subscribe, type SessionSnapshot } from "../../api/client";

// Re-renders the caller whenever the login state changes: a login, a logout in any tab, or a
// refresh that finds the login over.
export function useSessionState(): SessionSnapshot {
  return useSyncExternalStore(subscribe, getSessionState);
}
