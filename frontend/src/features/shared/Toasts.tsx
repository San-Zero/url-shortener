import { IconX } from "@tabler/icons-react";
import { useSyncExternalStore } from "react";
import { Button } from "@/components/ui/button";
import { dismissToast, getToasts, subscribeToToasts } from "./toasts";

// The messages of showToast, top right, styled like shadcn's destructive Alert. Each is
// role="alert": a screen reader announces it when it appears, without moving the focus.
export function Toasts() {
  const toasts = useSyncExternalStore(subscribeToToasts, getToasts);
  return (
    <div className="fixed top-4 right-4 z-50 flex w-[min(24rem,calc(100vw-2rem))] flex-col gap-2">
      {toasts.map((toast) => (
        <div
          key={toast.id}
          role="alert"
          className="flex items-start gap-2 rounded-lg border bg-card p-3 text-sm text-destructive shadow-lg"
        >
          <p className="flex-1">{toast.message}</p>
          <Button
            type="button"
            variant="ghost"
            size="icon-xs"
            aria-label="Dismiss"
            onClick={() => dismissToast(toast.key)}
          >
            <IconX aria-hidden="true" />
          </Button>
        </div>
      ))}
    </div>
  );
}
