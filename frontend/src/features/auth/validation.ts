// Checks run before a form is sent. Each one is the backend's rule or looser, never stricter:
// a value refused here is never sent, so a stricter rule would block a user the backend accepts,
// and no error would ever reach a log. The backend stays the authority; its 400 covers the rest.

// RegisterRequest's @Size(max = 255): Java and JavaScript both count UTF-16 units.
const EMAIL_MAX_LENGTH = 255;
// RegisterRequest's @MinCodePoints(15) and @BcryptPassword, both checked after NFKC normalisation.
// Its third rule, @NotCommonPassword, is checked only there: the list is not shipped to the browser.
const PASSWORD_MIN_CHARACTERS = 15;
const PASSWORD_MAX_BYTES = 72;

// Only "something@something": the backend's @Email accepts more than any short pattern would
// (café@x.com, "a b"@x.com), and the input is type="text" for the same reason.
export function checkEmail(value: string): string | null {
  if (value === "") {
    return "Enter your email.";
  }
  const at = value.lastIndexOf("@");
  if (at <= 0 || at === value.length - 1) {
    return "Enter an email address like name@example.com.";
  }
  return null;
}

// Login has no length limit on the email: its request checks only @NotBlank and @Email.
export function checkNewEmail(value: string): string | null {
  if (value.length > EMAIL_MAX_LENGTH) {
    return `Use an email address of at most ${EMAIL_MAX_LENGTH} characters.`;
  }
  return checkEmail(value);
}

// Login checks only that a password was typed: its request has no length rule either.
export function checkPassword(value: string): string | null {
  return value === "" ? "Enter your password." : null;
}

export function checkNewPassword(value: string): string | null {
  // Counted on the normalised form, as the backend does: 'ﬁ' becomes 'fi', two characters.
  const normalized = value.normalize("NFKC");
  if ([...normalized].length < PASSWORD_MIN_CHARACTERS) {
    return `Use at least ${PASSWORD_MIN_CHARACTERS} characters.`;
  }
  if (new TextEncoder().encode(normalized).length > PASSWORD_MAX_BYTES) {
    return "This password is too long: use fewer characters, or fewer non-English ones.";
  }
  return null;
}
