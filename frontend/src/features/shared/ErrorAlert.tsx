import type { ReactNode } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";

// What went wrong, in the page where it happened (a form, a list that did not load). shadcn's
// Alert is role="alert": a screen reader announces it as soon as it appears.
export function ErrorAlert({ children }: { children: ReactNode }) {
  return (
    <Alert variant="destructive">
      <AlertDescription>{children}</AlertDescription>
    </Alert>
  );
}
