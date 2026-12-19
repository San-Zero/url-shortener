import { useSyncExternalStore } from 'react'
import { dismissToast, getToasts, subscribeToToasts } from './toasts'

// The messages of showToast, top right. Each is role="alert": a screen reader announces it when
// it appears, without moving the focus.
export function Toasts() {
  const toasts = useSyncExternalStore(subscribeToToasts, getToasts)
  return (
    <div className="toasts">
      {toasts.map((toast) => (
        <div key={toast.id} role="alert" className="toast">
          <p>{toast.message}</p>
          <button type="button" aria-label="Dismiss" onClick={() => dismissToast(toast.key)}>
            ×
          </button>
        </div>
      ))}
    </div>
  )
}
