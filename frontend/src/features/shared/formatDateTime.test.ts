import { expect, test } from "vitest";
import { formatDateTime, formatDateTimeLines } from "./formatDateTime";

test.each([
  ["Asia/Taipei", "Dec 18, 2026, 3:30 PM GMT+8"],
  ["UTC", "Dec 18, 2026, 7:30 AM GMT+0"],
  ["America/New_York", "Dec 18, 2026, 2:30 AM GMT-5"],
])("shows the instant in %s with its offset", (timeZone, expected) => {
  expect(formatDateTime("2026-12-18T07:30:00Z", "en-US", timeZone)).toBe(expected);
});

test("shows the local date, which can differ from the UTC date the stats page uses", () => {
  expect(formatDateTime("2026-12-18T23:30:00Z", "en-US", "Asia/Taipei")).toBe(
    "Dec 19, 2026, 7:30 AM GMT+8",
  );
});

test.each([
  ["Asia/Taipei", ["Dec 18, 2026", "3:30 PM GMT+8"]],
  ["America/New_York", ["Dec 18, 2026", "2:30 AM GMT-5"]],
  ["Pacific/Kiritimati", ["Dec 18, 2026", "9:30 PM GMT+14"]],
])("splits the instant into a date and a time line in %s", (timeZone, expected) => {
  expect(formatDateTimeLines("2026-12-18T07:30:00Z", "en-US", timeZone)).toEqual(expected);
});

test("puts the local date, not the UTC one, on the date line", () => {
  expect(formatDateTimeLines("2026-12-18T23:30:00Z", "en-US", "Asia/Taipei")).toEqual([
    "Dec 19, 2026",
    "7:30 AM GMT+8",
  ]);
});
