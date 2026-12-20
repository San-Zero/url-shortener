import { afterEach, beforeEach, expect, test, vi } from "vitest";
import { formatUtcDate } from "./formatUtcDate";

// West of UTC, where a date read as an instant and shown in the local zone falls back a day.
// In Taiwan (east of UTC) both readings give the same date, so a test there could not tell.
beforeEach(() => {
  vi.stubEnv("TZ", "America/New_York");
});

afterEach(() => {
  vi.unstubAllEnvs();
});

test("runs west of UTC, where the bug would show", () => {
  expect(
    new Intl.DateTimeFormat("en-US", { day: "numeric" }).format(new Date("2026-12-13T00:00:00Z")),
  ).toBe("12");
});

test.each([
  ["2026-12-13", "Sun, Dec 13"],
  ["2026-12-19", "Sat, Dec 19"],
  // The first and last day of a year: the year is not shown, so these only pin the day.
  ["2027-01-01", "Fri, Jan 1"],
  ["2026-12-31", "Thu, Dec 31"],
])("shows %s as the UTC day it names", (date, expected) => {
  expect(formatUtcDate(date, "en-US")).toBe(expected);
});
