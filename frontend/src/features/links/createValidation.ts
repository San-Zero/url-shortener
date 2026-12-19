// Checks run before a link is created: each is CreateUrlRequest's rule or looser, never stricter
// (the same principle as features/auth/validation.ts). Whether the URL is http(s) with a host,
// its length, and the reserved aliases are left to the backend: its 400 says which.

// @Size(max = 50): Java and JavaScript both count UTF-16 units.
const ALIAS_MAX_LENGTH = 50;
// @Pattern("^[a-zA-Z0-9_-]+$"), matched against the whole value as Java does.
const ALIAS_PATTERN = /^[A-Za-z0-9_-]+$/;

// Only empty is refused: a value of spaces is sent, and the backend's @NotBlank answers.
export function checkOriginalUrl(value: string): string | null {
  return value === "" ? "Enter the URL to shorten." : null;
}

// Optional: empty means "no alias", and the field is left out of the request.
export function checkAlias(value: string): string | null {
  if (value === "") {
    return null;
  }
  if (value.length > ALIAS_MAX_LENGTH) {
    return `Use an alias of at most ${ALIAS_MAX_LENGTH} characters.`;
  }
  if (!ALIAS_PATTERN.test(value)) {
    return "Use only letters, digits, hyphens (-) and underscores (_).";
  }
  return null;
}
