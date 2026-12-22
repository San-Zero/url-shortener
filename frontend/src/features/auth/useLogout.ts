import { useState } from "react";
import { logout, type ApiError } from "../../api/client";
import { formatWait } from "../shared/formFailure";
import { showToast } from "../shared/toasts";

export const LOGOUT_TOAST = "logout";

// On success there is nothing to do here: the login state changes, in this tab and the others,
// and the guards move every page that needs a login. Layout removes the failure message then.
export function useLogout() {
  const [sending, setSending] = useState(false);

  async function logOut() {
    setSending(true);
    const result = await logout();
    setSending(false);
    // Any failure (network, 429, 5xx, a lock that never came) leaves this tab logged in.
    if (!result.ok) {
      showToast(LOGOUT_TOAST, logoutFailureMessage(result.error));
    }
  }

  return { logOut, sending };
}

// A 429 is this address sending too many requests, not a problem on our side.
function logoutFailureMessage(error: ApiError): string {
  if (error.kind === "http" && error.status === 429) {
    const wait =
      error.retryAfterSeconds === null
        ? "in a moment"
        : `in ${formatWait(error.retryAfterSeconds)}`;
    return `Too many requests from your network. You are still logged in: try logging out again ${wait}.`;
  }
  return "This is a problem on our side, not something you did. You are still logged in: please try logging out again in a moment.";
}
