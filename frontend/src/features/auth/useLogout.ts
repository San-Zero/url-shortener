import { useState } from 'react'
import { logout } from '../../api/client'

// On success there is nothing to do here: the login state changes, in this tab and the others,
// and the guards move every page that needs a login.
export function useLogout() {
  const [sending, setSending] = useState(false)
  const [failed, setFailed] = useState(false)

  async function logOut() {
    setSending(true)
    setFailed(false)
    const result = await logout()
    setSending(false)
    // Any failure (network, 429, 5xx, a lock that never came) leaves this tab logged in.
    setFailed(!result.ok)
  }

  return { logOut, sending, failed }
}
