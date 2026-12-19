const OPTIONS: Intl.DateTimeFormatOptions = {
  year: "numeric",
  month: "short",
  day: "numeric",
  hour: "numeric",
  minute: "2-digit",
  // The offset is always shown ("GMT+8"): the stats page buckets days in UTC, and a time
  // without its zone could not be compared with those dates.
  timeZoneName: "shortOffset",
};

// An ISO instant from the API ("2026-12-18T07:30:00Z") in the user's own time zone, e.g.
// "Dec 18, 2026, 3:30 PM GMT+8". locale and timeZone are for tests; the page leaves them out.
export function formatDateTime(iso: string, locale?: string, timeZone?: string): string {
  return new Intl.DateTimeFormat(locale, { ...OPTIONS, timeZone }).format(new Date(iso));
}

// The same instant in two lines for a narrow table column: ["Dec 18, 2026", "3:30 PM GMT+8"].
// Two formatters rather than splitting the one above: where the comma falls depends on the locale.
export function formatDateTimeLines(
  iso: string,
  locale?: string,
  timeZone?: string,
): [date: string, time: string] {
  const instant = new Date(iso);
  const { year, month, day, hour, minute, timeZoneName } = OPTIONS;
  return [
    new Intl.DateTimeFormat(locale, { year, month, day, timeZone }).format(instant),
    new Intl.DateTimeFormat(locale, { hour, minute, timeZoneName, timeZone }).format(instant),
  ];
}
