import { useState, type FormEvent } from "react";
import { Link, useLocation } from "react-router";
import { login } from "../../api/client";
import { Button } from "@/components/ui/button";
import { Field } from "../shared/Field";
import { FormPage } from "../shared/FormPage";
import { FormStatus } from "../shared/FormStatus";
import { describeFailure, fieldFailure, type FormFailure } from "../shared/formFailure";
import { useCountdown } from "../shared/useCountdown";
import { register } from "./api";
import { checkNewEmail, checkNewPassword } from "./validation";

const KNOWN_TYPES = {
  "/problems/duplicate-email": "An account with this email already exists. Log in instead.",
  "/problems/registration-closed": "Registration is temporarily closed.",
  "/problems/registration-quota-exhausted":
    "The site can't take any more new accounts for now. Please try again later.",
};
const FIELDS = ["email", "password"];

// The request may have reached the server before the connection failed: sending it again
// would then answer "already exists", which is why logging in comes first.
const REGISTER_NETWORK_MESSAGE =
  "Can't reach the server, so we can't tell whether your account was created. Try logging in first; if that fails, register again.";

export function RegisterPage() {
  const location = useLocation();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [failure, setFailure] = useState<FormFailure | null>(null);
  const [sending, setSending] = useState(false);
  const [created, setCreated] = useState(false);
  const [retryIn, startRetryCountdown] = useCountdown();

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const invalid = fieldFailure({
      email: checkNewEmail(email),
      password: checkNewPassword(password),
    });
    setFailure(invalid);
    if (invalid !== null) {
      return;
    }
    setSending(true);
    const registered = await register(email, password);
    if (!registered.ok) {
      setSending(false);
      const next =
        registered.error.kind === "network"
          ? { message: REGISTER_NETWORK_MESSAGE, fields: {}, retryAfterSeconds: null }
          : describeFailure(registered.error, KNOWN_TYPES, FIELDS);
      setFailure(next);
      if (next.retryAfterSeconds !== null) {
        startRetryCountdown(next.retryAfterSeconds);
      }
      return;
    }
    // Registering does not log in. On success the guard moves the user on, as after any login.
    const loggedIn = await login(email, password);
    setSending(false);
    if (!loggedIn.ok) {
      setCreated(true);
    }
  }

  if (created) {
    return (
      <FormPage title="Register">
        <p role="status">
          Your account was created, but we couldn't log you in. Please log in to continue.
        </p>
        <p>
          <Link to="/login" state={location.state}>
            Log in
          </Link>
        </p>
      </FormPage>
    );
  }

  return (
    <FormPage title="Register">
      <form onSubmit={handleSubmit} noValidate className="grid gap-4">
        <FormStatus failure={failure} retryIn={retryIn} />
        <Field
          id="email"
          label="Email"
          type="text"
          inputMode="email"
          autoComplete="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          error={failure?.fields.email}
        />
        <Field
          id="password"
          label="Password"
          type="password"
          autoComplete="new-password"
          hint="At least 15 characters. A few words together work well."
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          error={failure?.fields.password}
        />
        <ul className="grid list-disc gap-1 pl-5 text-sm text-muted-foreground">
          <li>Save your password: a lost password can't be recovered.</li>
          <li>Short links are public, and short codes can be guessed.</li>
          <li>
            <Link to="/privacy">What we store and for how long</Link>
          </li>
        </ul>
        <Button type="submit" size="lg" disabled={sending || retryIn > 0}>
          {sending ? "Creating your account…" : "Register"}
        </Button>
      </form>
      <p className="text-sm text-muted-foreground">
        Already have an account?{" "}
        <Link to="/login" state={location.state}>
          Log in
        </Link>
      </p>
    </FormPage>
  );
}
