// How long a logged-in user's link lives. Fixed choices rather than a date picker: the moment
// is "now plus a length", so no date string is ever parsed and no time zone is involved.
// Links created without logging in have no choice: the backend gives them its own limit.

const HOUR_MS = 60 * 60 * 1000;
const DAY_MS = 24 * HOUR_MS;

export const EXPIRY_CHOICES = [
  { value: "never", label: "Never", lengthMs: null },
  { value: "1h", label: "1 hour", lengthMs: HOUR_MS },
  { value: "1d", label: "1 day", lengthMs: DAY_MS },
  { value: "7d", label: "7 days", lengthMs: 7 * DAY_MS },
  { value: "30d", label: "30 days", lengthMs: 30 * DAY_MS },
  // 364 days, not exactly one year. The backend allows at most one calendar year from its own
  // clock (@MaxYearsFromNow(1)), and a calendar year is never shorter than 365 days. Exactly one
  // year from the browser's clock would be refused whenever that clock runs ahead of the
  // server's, by a second or (with a wrong time zone setting) by hours. The page shows the
  // moment the backend stored, so the missing day is not hidden.
  { value: "1y", label: "1 year", lengthMs: 364 * DAY_MS },
] as const;

export type ExpiryChoice = (typeof EXPIRY_CHOICES)[number]["value"];

export const DEFAULT_EXPIRY: ExpiryChoice = "never";

// The expiresAt to send, or undefined for a link that never expires (the field is left out).
export function expiresAtFor(choice: ExpiryChoice, now: Date): string | undefined {
  const { lengthMs } =
    EXPIRY_CHOICES.find((option) => option.value === choice) ?? EXPIRY_CHOICES[0];
  return lengthMs === null ? undefined : new Date(now.getTime() + lengthMs).toISOString();
}

export function isExpiryChoice(value: string): value is ExpiryChoice {
  return EXPIRY_CHOICES.some((option) => option.value === value);
}
