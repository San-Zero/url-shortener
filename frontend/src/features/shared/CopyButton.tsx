import { useState } from 'react'

type CopyState = 'idle' | 'copied' | 'failed'

// Copies text to the clipboard. navigator.clipboard exists only on https and localhost, and
// writeText can still be refused (permissions, a page without focus): then the user is asked to
// copy by hand, which always works because the text is on the page.
// label names what is copied, for screen readers: several Copy buttons can share one page.
export function CopyButton({ text, label }: { text: string; label: string }) {
  const [state, setState] = useState<CopyState>('idle')

  async function copy() {
    try {
      await navigator.clipboard.writeText(text)
      setState('copied')
    } catch {
      setState('failed')
    }
  }

  return (
    <>
      <button type="button" onClick={copy} aria-label={`Copy ${label}`}>
        Copy
      </button>
      {/* role="status" makes a screen reader announce the result without moving focus. */}
      <span role="status" className={state === 'failed' ? 'form-error' : undefined}>
        {state === 'copied' && ' Copied'}
        {state === 'failed' && " Couldn't copy. Select the link and copy it yourself."}
      </span>
    </>
  )
}
