import { useState, type FormEvent } from "react";
import { Link } from "react-router";
import type { ApiError } from "../../api/client";
import { useSessionState } from "../auth/useSessionState";
import { ExternalLink } from "../shared/ExternalLink";
import { Button } from "@/components/ui/button";
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { ErrorAlert } from "../shared/ErrorAlert";
import { Field, FieldLayout } from "../shared/Field";
import { FormPage } from "../shared/FormPage";
import { formatDateTime } from "../shared/formatDateTime";
import { FormStatus } from "../shared/FormStatus";
import { describeFailure, fieldFailure, type FormFailure } from "../shared/formFailure";
import { ShortLink } from "../shared/ShortLink";
import { useCountdown } from "../shared/useCountdown";
import { createUrl, type CreatedUrl, type CreateUrlRequest } from "./api";
import { checkAlias, checkOriginalUrl } from "./createValidation";
import {
  DEFAULT_EXPIRY,
  EXPIRY_CHOICES,
  expiresAtFor,
  isExpiryChoice,
  type ExpiryChoice,
} from "./expiry";

const DUPLICATE_ALIAS = "/problems/duplicate-alias";
const INVALID_ALIAS = "/problems/invalid-alias";

const KNOWN_TYPES = {
  "/problems/anonymous-quota-exhausted":
    "Too many links have been created without logging in for now. Log in to create one, or try again later.",
  // No "try again later": this answer says how long, and FormStatus adds it.
  "/problems/daily-link-limit-reached":
    "You have created as many links as one account can in 24 hours.",
};
const FIELDS = ["originalUrl", "customAlias", "expiresAt"];

// A 401 without a token means the backend does not take anonymous links (switched off, or an
// alias sent without a login). A logged-in request never gets here with a 401: the API client
// refreshes, and if the login is over the error is 'loggedOut' instead.
const LOGIN_REQUIRED_MESSAGE =
  "Creating links without logging in is not available right now. Please log in.";

// The request may have reached the server before the connection failed: the link may exist.
const UNKNOWN_OUTCOME = "Can't reach the server, so we can't tell whether your link was created.";

export function CreatePage() {
  const loggedIn = useSessionState() === "loggedIn";
  const [originalUrl, setOriginalUrl] = useState("");
  const [alias, setAlias] = useState("");
  const [expiry, setExpiry] = useState<ExpiryChoice>(DEFAULT_EXPIRY);
  const [failure, setFailure] = useState<FormFailure | null>(null);
  // The alias of a request that ended in 'network' (null: it had none), or undefined when the
  // last request got an answer. A 409 for that same alias next time may be the user's own link.
  const [unknownOutcome, setUnknownOutcome] = useState<{ alias: string | null } | undefined>(
    undefined,
  );
  const [created, setCreated] = useState<CreatedUrl | null>(null);
  const [sending, setSending] = useState(false);
  const [retryIn, startRetryCountdown] = useCountdown();

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    // Alias and expiry only with a login: the fields are gone once another tab logs out.
    const sentAlias = loggedIn && alias !== "" ? alias : undefined;
    const invalid = fieldFailure({
      originalUrl: checkOriginalUrl(originalUrl),
      customAlias: sentAlias === undefined ? null : checkAlias(sentAlias),
    });
    setFailure(invalid);
    if (invalid !== null) {
      return;
    }
    const request: CreateUrlRequest = {
      originalUrl,
      customAlias: sentAlias,
      expiresAt: loggedIn ? expiresAtFor(expiry, new Date()) : undefined,
    };
    const earlierUnknown = unknownOutcome;
    setCreated(null);
    setUnknownOutcome(undefined);
    setSending(true);
    const result = await createUrl(request);
    setSending(false);
    if (result.ok) {
      setCreated(result.data);
      setOriginalUrl("");
      setAlias("");
      setExpiry(DEFAULT_EXPIRY);
      return;
    }
    if (result.error.kind === "network") {
      // The form keeps what was typed: the message says how to find out before sending again.
      setUnknownOutcome({ alias: sentAlias ?? null });
      return;
    }
    const next = describeCreateFailure(result.error, sentAlias, earlierUnknown);
    setFailure(next);
    if (next.retryAfterSeconds !== null) {
      startRetryCountdown(next.retryAfterSeconds);
    }
  }

  return (
    <FormPage title="Create a short link">
      {created !== null && <CreatedLink url={created} />}
      <form onSubmit={handleSubmit} noValidate className="grid gap-4">
        <FormStatus failure={failure} retryIn={retryIn} />
        {unknownOutcome !== undefined && (
          <ErrorAlert>
            {UNKNOWN_OUTCOME}{" "}
            {loggedIn ? (
              <>
                Check <Link to="/links">My links</Link> before trying again.
              </>
            ) : (
              "Trying again may create a second link."
            )}
          </ErrorAlert>
        )}
        <Field
          id="originalUrl"
          label="Long URL"
          type="text"
          inputMode="url"
          placeholder="https://example.com/a/very/long/path"
          value={originalUrl}
          onChange={(event) => setOriginalUrl(event.target.value)}
          error={failure?.fields.originalUrl}
        />
        {loggedIn && (
          <>
            <Field
              id="customAlias"
              label="Alias (optional)"
              type="text"
              hint="Letters, digits, - and _. Leave empty for a generated code."
              value={alias}
              onChange={(event) => setAlias(event.target.value)}
              error={failure?.fields.customAlias}
            />
            <ExpirySelect value={expiry} onChange={setExpiry} error={failure?.fields.expiresAt} />
          </>
        )}
        <Button type="submit" size="lg" disabled={sending || retryIn > 0}>
          {sending ? "Creating…" : "Create"}
        </Button>
      </form>
      {!loggedIn && (
        <p className="text-sm text-muted-foreground">
          Links created without logging in expire within 24 hours and can't have an alias.{" "}
          <Link to="/login">Log in</Link> to choose both.
        </p>
      )}
    </FormPage>
  );
}

function describeCreateFailure(
  error: ApiError,
  sentAlias: string | undefined,
  earlierUnknown: { alias: string | null } | undefined,
): FormFailure {
  if (error.kind === "http" && error.status === 401) {
    return { message: LOGIN_REQUIRED_MESSAGE, fields: {}, retryAfterSeconds: null };
  }
  if (error.kind === "http" && error.type === DUPLICATE_ALIAS) {
    // The earlier request may have created this very link before its answer was lost.
    const maybeOwn = sentAlias !== undefined && earlierUnknown?.alias === sentAlias;
    return {
      message: null,
      fields: {
        customAlias: maybeOwn
          ? "This alias is taken, possibly by the link your last attempt created. Check My links."
          : "This alias is already taken. Choose another one.",
      },
      retryAfterSeconds: null,
    };
  }
  if (error.kind === "http" && error.type === INVALID_ALIAS) {
    return {
      message: null,
      fields: { customAlias: "This alias is reserved. Choose another one." },
      retryAfterSeconds: null,
    };
  }
  return describeFailure(error, KNOWN_TYPES, FIELDS);
}

function CreatedLink({ url }: { url: CreatedUrl }) {
  return (
    <section
      aria-labelledby="created-heading"
      className="grid gap-1 rounded-lg border bg-muted/50 p-4 text-sm"
    >
      <h2 id="created-heading" className="text-base">
        Your short link is ready
      </h2>
      <p>
        <ShortLink code={url.customAlias ?? url.shortCode} />
      </p>
      <p>
        Goes to <ExternalLink url={url.originalUrl} />
      </p>
      {/* The stored value, not the choice: the backend may have shortened it. */}
      <p>
        {url.expiresAt === null ? "Never expires." : `Expires ${formatDateTime(url.expiresAt)}.`}
      </p>
    </section>
  );
}

// Field renders an <input>; FieldLayout gives this select the same label and error. shadcn's
// Select (Base UI), not a native <select>: its open list follows the theme, where the browser's
// own list cannot be styled. The trigger is a button, which the label names.
function ExpirySelect({
  value,
  onChange,
  error,
}: {
  value: ExpiryChoice;
  onChange: (value: ExpiryChoice) => void;
  error: string | undefined;
}) {
  return (
    <FieldLayout id="expiresAt" label="Expires after" error={error}>
      {(describedBy) => (
        <Select
          items={EXPIRY_CHOICES}
          value={value}
          onValueChange={(next) => {
            if (typeof next === "string" && isExpiryChoice(next)) {
              onChange(next);
            }
          }}
        >
          <SelectTrigger
            id="expiresAt"
            className="w-full"
            aria-invalid={error !== undefined}
            aria-describedby={describedBy}
          >
            <SelectValue />
          </SelectTrigger>
          <SelectContent alignItemWithTrigger={false}>
            <SelectGroup>
              {EXPIRY_CHOICES.map((choice) => (
                <SelectItem key={choice.value} value={choice.value}>
                  {choice.label}
                </SelectItem>
              ))}
            </SelectGroup>
          </SelectContent>
        </Select>
      )}
    </FieldLayout>
  );
}
