import { ErrorAlert } from "./ErrorAlert";
import { formatWait, type FormFailure } from "./formFailure";

// The message above a form: the countdown of a 429, or what went wrong.
export function FormStatus({ failure, retryIn }: { failure: FormFailure | null; retryIn: number }) {
  return (
    <>
      {retryIn > 0 && (
        <ErrorAlert>Too many attempts. Try again in {formatWait(retryIn)}.</ErrorAlert>
      )}
      {failure?.message && <ErrorAlert>{failure.message}</ErrorAlert>}
    </>
  );
}
