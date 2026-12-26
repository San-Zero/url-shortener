import { ErrorAlert } from "./ErrorAlert";
import { formatWait, type FormFailure } from "./formFailure";

// The message above a form: the countdown of a 429, or what went wrong.
export function FormStatus({ failure, retryIn }: { failure: FormFailure | null; retryIn: number }) {
  const message = failure?.message ?? null;
  if (retryIn > 0) {
    return (
      <ErrorAlert>
        {message ?? "Too many attempts."} Try again in {formatWait(retryIn)}.
      </ErrorAlert>
    );
  }
  // Once a wait is over, the limit it was about no longer holds: say nothing.
  if (message === null || failure?.retryAfterSeconds != null) {
    return null;
  }
  return <ErrorAlert>{message}</ErrorAlert>;
}
