import type { InputHTMLAttributes, ReactNode } from "react";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";

type FieldProps = {
  id: string;
  label: string;
  error?: string;
  hint?: string;
} & InputHTMLAttributes<HTMLInputElement>;

// A labelled input with its hint and error. aria-describedby makes a screen reader read both
// when the input gets focus, and aria-invalid marks the input itself (shadcn's Input turns red).
export function Field({ id, label, error, hint, ...input }: FieldProps) {
  return (
    <FieldLayout id={id} label={label} error={error} hint={hint}>
      {(describedBy) => (
        <Input
          id={id}
          aria-invalid={error !== undefined}
          aria-describedby={describedBy}
          {...input}
        />
      )}
    </FieldLayout>
  );
}

// The label, hint and error around any control (an input, a select). children gets the
// aria-describedby value to put on the control.
export function FieldLayout({
  id,
  label,
  error,
  hint,
  children,
}: {
  id: string;
  label: string;
  error?: string;
  hint?: string;
  children: (describedBy: string | undefined) => ReactNode;
}) {
  const hintId = `${id}-hint`;
  const errorId = `${id}-error`;
  const describedBy = [hint && hintId, error && errorId].filter(Boolean).join(" ");
  return (
    <div className="grid gap-2">
      <Label htmlFor={id}>{label}</Label>
      {children(describedBy === "" ? undefined : describedBy)}
      {hint && (
        <p id={hintId} className="text-sm text-muted-foreground">
          {hint}
        </p>
      )}
      {error && (
        <p id={errorId} className="text-sm text-destructive">
          {error}
        </p>
      )}
    </div>
  );
}
