import { formatWait, type FormFailure } from './formFailure'

// The message above a form: the countdown of a 429, or what went wrong. role="alert" makes a
// screen reader announce it as soon as it appears.
export function FormStatus({ failure, retryIn }: { failure: FormFailure | null; retryIn: number }) {
  return (
    <>
      {retryIn > 0 && (
        <p role="alert" className="form-error">
          Too many attempts. Try again in {formatWait(retryIn)}.
        </p>
      )}
      {failure?.message && (
        <p role="alert" className="form-error">
          {failure.message}
        </p>
      )}
    </>
  )
}
