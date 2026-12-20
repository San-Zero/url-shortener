import { IconCheck, IconCopy } from "@tabler/icons-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { dismissToast, showToast } from "./toasts";

// Copies text to the clipboard. navigator.clipboard exists only on https and localhost, and
// writeText can still be refused (permissions, a page without focus): then the user is asked to
// copy by hand, which always works because the text is on the page. That request is a toast,
// removed again once a copy of the same text succeeds.
// label names what is copied, for screen readers: several Copy buttons can share one page.
// The button shows only an icon (a check once copied); title shows "Copy" on hover, and the
// status text is for screen readers. The check stays until the next click: no timer to reset it.
export function CopyButton({ text, label }: { text: string; label: string }) {
  const [copied, setCopied] = useState(false);
  const toastKey = `copy:${text}`;

  async function copy() {
    try {
      await navigator.clipboard.writeText(text);
      setCopied(true);
      dismissToast(toastKey);
    } catch {
      setCopied(false);
      showToast(toastKey, `Couldn't copy ${label}. Select the link and copy it yourself.`);
    }
  }

  return (
    <>
      <Button
        type="button"
        variant="ghost"
        size="icon-xs"
        onClick={copy}
        aria-label={`Copy ${label}`}
        title="Copy"
      >
        {copied ? <IconCheck aria-hidden="true" /> : <IconCopy aria-hidden="true" />}
      </Button>
      {/* role="status" makes a screen reader announce the result without moving focus. */}
      <span role="status" className="sr-only">
        {copied && " Copied"}
      </span>
    </>
  );
}
