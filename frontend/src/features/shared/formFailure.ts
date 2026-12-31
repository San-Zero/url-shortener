import type { ApiError, HttpError } from "../../api/client";

export const NETWORK_MESSAGE = "Can't reach the server. Please try again in a moment.";

const VALIDATION_ERROR = "/problems/validation-error";

// What a form shows after a failed request, or after its own checks refused the input.
export type FormFailure = {
  // Shown above the form; null when the messages next to the fields say it all.
  message: string | null;
  // Shown next to the inputs, by field name.
  fields: Partial<Record<string, string>>;
  // A 429 that said how long to wait: the form counts down and refuses to send until then.
  retryAfterSeconds: number | null;
};

export function fieldFailure(fields: Partial<Record<string, string | null>>): FormFailure | null {
  const messages: Partial<Record<string, string>> = {};
  for (const [name, message] of Object.entries(fields)) {
    if (message) {
      messages[name] = message;
    }
  }
  return Object.keys(messages).length === 0
    ? null
    : { message: null, fields: messages, retryAfterSeconds: null };
}

// knownTypes holds the form's own sentence for each problem type it expects. Only the type is
// branched on: it is the contract, while the backend's title and detail may change wording.
// The one exception is a validation error's per-field detail: the backend names only the field,
// not which rule failed, so its own detail is the only precise text there is.
export function describeFailure(
  error: ApiError,
  knownTypes: Readonly<Partial<Record<string, string>>>,
  fieldNames: readonly string[],
): FormFailure {
  if (error.kind === "network") {
    return { message: NETWORK_MESSAGE, fields: {}, retryAfterSeconds: null };
  }
  if (error.kind === "loggedOut") {
    return {
      message: "Your login has ended. Please log in again.",
      fields: {},
      retryAfterSeconds: null,
    };
  }
  const retryAfterSeconds = error.status === 429 ? error.retryAfterSeconds : null;
  const known = knownTypes[error.type];
  if (known !== undefined) {
    return { message: known, fields: {}, retryAfterSeconds };
  }
  if (error.status === 429) {
    // With a number the form shows its countdown instead of a message.
    return {
      message:
        retryAfterSeconds === null
          ? "Too many attempts. Please wait a moment and try again."
          : null,
      fields: {},
      retryAfterSeconds,
    };
  }
  if (error.type === VALIDATION_ERROR) {
    const fields: Partial<Record<string, string>> = {};
    let unmatched = false;
    for (const { field, detail } of error.fieldErrors) {
      if (field !== null && detail !== null && fieldNames.includes(field)) {
        const earlier = fields[field];
        fields[field] = earlier === undefined ? detail : `${earlier} ${detail}`;
      } else {
        unmatched = true;
      }
    }
    return {
      message:
        unmatched || Object.keys(fields).length === 0 ? "Please check what you entered." : null,
      fields,
      retryAfterSeconds: null,
    };
  }
  return { message: unexpectedErrorMessage(error.requestId), fields: {}, retryAfterSeconds: null };
}

// For the pages and toasts that have no countdown (stats, link list, deactivate). Their 429 is this
// account's own limit (B-48), not a problem on our side, and its wait is only a few seconds.
export function httpErrorMessage(error: HttpError): string {
  if (error.status === 429) {
    const wait =
      error.retryAfterSeconds === null
        ? "in a moment"
        : `in ${formatWait(error.retryAfterSeconds)}`;
    return `Too many requests from your account. Please try again ${wait}.`;
  }
  return unexpectedErrorMessage(error.requestId);
}

// The request id finds this request in nginx's and the app's logs when the user reports it.
export function unexpectedErrorMessage(requestId: string | null): string {
  const reference =
    requestId === null ? "" : ` If it keeps happening, please report request ID ${requestId}.`;
  return `Something went wrong on our side.${reference}`;
}

// A 429's wait. Over a minute it is shown in minutes, rounded up so the wait is never understated:
// the anonymous-create limit refills one link an hour, and "1653 s" means little to anyone.
// Over an hour, in hours and minutes: the daily link limit can ask for almost 24 hours.
export function formatWait(seconds: number): string {
  if (seconds <= 60) {
    return `${seconds} s`;
  }
  const minutes = Math.ceil(seconds / 60);
  if (minutes <= 60) {
    return `${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return rest === 0 ? `${hours} h` : `${hours} h ${rest} min`;
}
