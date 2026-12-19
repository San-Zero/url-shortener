import { useState } from 'react'
import { dismissToast, showToast } from './toasts'

// Copies text to the clipboard. navigator.clipboard exists only on https and localhost, and
// writeText can still be refused (permissions, a page without focus): then the user is asked to
// copy by hand, which always works because the text is on the page. That request is a toast,
// removed again once a copy of the same text succeeds.
// label names what is copied, for screen readers: several Copy buttons can share one page.
export function CopyButton({ text, label }: { text: string; label: string }) {
  const [copied, setCopied] = useState(false)
  const toastKey = `copy:${text}`

  async function copy() {
    try {
      await navigator.clipboard.writeText(text)
      setCopied(true)
      dismissToast(toastKey)
    } catch {
      setCopied(false)
      showToast(toastKey, `Couldn't copy ${label}. Select the link and copy it yourself.`)
    }
  }

  return (
    <>
      <button type="button" onClick={copy} aria-label={`Copy ${label}`}>
        Copy
      </button>
      {/* role="status" makes a screen reader announce the result without moving focus. */}
      <span role="status">{copied && ' Copied'}</span>
    </>
  )
}
