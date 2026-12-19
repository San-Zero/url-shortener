// A bucket's date is a label for a UTC day, not an instant. Shown in the browser's own zone,
// "2026-12-13" (UTC midnight) would read "Dec 12" anywhere west of UTC. locale is for tests;
// the page leaves it out.
export function formatUtcDate(date: string, locale?: string): string {
  return new Intl.DateTimeFormat(locale, {
    weekday: "short",
    month: "short",
    day: "numeric",
    timeZone: "UTC",
  }).format(new Date(`${date}T00:00:00Z`));
}
