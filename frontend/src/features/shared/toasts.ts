// Messages about an action that failed (deactivate, copy, log out), shown in the top-right corner
// by <Toasts>. They stay until the user closes them, or until the code that showed one removes it
// because it is no longer true (the same action succeeded, the login ended).
// Plain TypeScript, read with useSyncExternalStore like the login state: any component can show
// or remove a message without passing it down through props.

export type Toast = {
  // Every message gets a new id, also when it replaces one with the same key: React then mounts
  // a new element, and a screen reader announces it again.
  id: number;
  // What the message is about ("logout", "deactivate:abc"): one message per key.
  key: string;
  message: string;
};

let toasts: readonly Toast[] = [];
let nextId = 1;
const listeners = new Set<() => void>();

function update(next: readonly Toast[]) {
  toasts = next;
  for (const listener of listeners) {
    listener();
  }
}

// Replaces the message with the same key, and puts it last (newest at the bottom).
export function showToast(key: string, message: string) {
  update([...toasts.filter((toast) => toast.key !== key), { id: nextId++, key, message }]);
}

export function dismissToast(key: string) {
  if (toasts.some((toast) => toast.key === key)) {
    update(toasts.filter((toast) => toast.key !== key));
  }
}

// For tests: the messages outlive a rendered component, so each test starts from none.
export function dismissAllToasts() {
  update([]);
}

export function subscribeToToasts(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

// The same array until something changes: useSyncExternalStore compares snapshots with Object.is.
export function getToasts(): readonly Toast[] {
  return toasts;
}
