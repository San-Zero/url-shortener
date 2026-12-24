import { useState, type FormEvent } from "react";
import { Link, useLocation } from "react-router";
import { login } from "../../api/client";
import { Button } from "@/components/ui/button";
import { Field } from "../shared/Field";
import { FormPage } from "../shared/FormPage";
import { FormStatus } from "../shared/FormStatus";
import { describeFailure, fieldFailure, type FormFailure } from "../shared/formFailure";
import { useCountdown } from "../shared/useCountdown";
import { checkEmail, checkPassword } from "./validation";

const KNOWN_TYPES = {
  "/problems/invalid-credentials": "Wrong email or password.",
  "/problems/account-suspended":
    "This account has been suspended. If you think this is a mistake, write to abuse@sanzero.me.",
};
const FIELDS = ["email", "password"];

export function LoginPage() {
  const location = useLocation();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [failure, setFailure] = useState<FormFailure | null>(null);
  const [sending, setSending] = useState(false);
  const [retryIn, startRetryCountdown] = useCountdown();

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const invalid = fieldFailure({ email: checkEmail(email), password: checkPassword(password) });
    setFailure(invalid);
    if (invalid !== null) {
      return;
    }
    setSending(true);
    const result = await login(email, password);
    setSending(false);
    // Nothing to do on success: the login state changes, and the guard around this page moves
    // the user on (back to where they were going). Only a failure is this page's business.
    if (!result.ok) {
      const next = describeFailure(result.error, KNOWN_TYPES, FIELDS);
      setFailure(next);
      if (next.retryAfterSeconds !== null) {
        startRetryCountdown(next.retryAfterSeconds);
      }
    }
  }

  return (
    <FormPage title="Log in">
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
          autoComplete="current-password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          error={failure?.fields.password}
        />
        <Button type="submit" size="lg" disabled={sending || retryIn > 0}>
          {sending ? "Logging in…" : "Log in"}
        </Button>
      </form>
      <p className="text-sm text-muted-foreground">
        No account yet? {/* Passes on where the user was going, so registering still ends there. */}
        <Link to="/register" state={location.state}>
          Register
        </Link>
      </p>
    </FormPage>
  );
}
