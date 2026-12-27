import { describe, expect, test } from "vitest";
import type { HttpError } from "../../api/client";
import {
  describeFailure,
  fieldFailure,
  formatWait,
  httpErrorMessage,
  NETWORK_MESSAGE,
} from "./formFailure";

function httpError(overrides: Partial<HttpError>): HttpError {
  return {
    kind: "http",
    status: 400,
    type: "about:blank",
    title: "Bad Request",
    detail: null,
    requestId: null,
    retryAfterSeconds: null,
    fieldErrors: [],
    ...overrides,
  };
}

const KNOWN = { "/problems/invalid-credentials": "Wrong email or password." };
const FIELDS = ["email", "password"];

describe("describeFailure", () => {
  test("uses the form’s own sentence for a known type, never the backend’s detail", () => {
    const error = httpError({
      status: 401,
      type: "/problems/invalid-credentials",
      detail: "Invalid email or password",
    });

    expect(describeFailure(error, KNOWN, FIELDS).message).toBe("Wrong email or password.");
  });

  test("puts validation details next to their fields, with no message above", () => {
    const error = httpError({
      type: "/problems/validation-error",
      fieldErrors: [
        { field: "email", detail: "must be a well-formed email address" },
        { field: "password", detail: "first" },
        { field: "password", detail: "second" },
      ],
    });

    const failure = describeFailure(error, KNOWN, FIELDS);

    expect(failure.message).toBeNull();
    expect(failure.fields).toEqual({
      email: "must be a well-formed email address",
      password: "first second",
    });
  });

  test("adds a message above when a validation error names a field the form does not have", () => {
    const error = httpError({
      type: "/problems/validation-error",
      fieldErrors: [{ field: "somethingElse", detail: "must not be null" }],
    });

    expect(describeFailure(error, KNOWN, FIELDS).message).toBe("Please check what you entered.");
  });

  test("passes on the wait of a 429, with no message (the form counts down)", () => {
    const failure = describeFailure(
      httpError({ status: 429, retryAfterSeconds: 30 }),
      KNOWN,
      FIELDS,
    );

    expect(failure.retryAfterSeconds).toBe(30);
    expect(failure.message).toBeNull();
  });

  test('says "wait a moment" for a 429 without Retry-After', () => {
    const failure = describeFailure(httpError({ status: 429 }), KNOWN, FIELDS);

    expect(failure.retryAfterSeconds).toBeNull();
    expect(failure.message).toContain("wait a moment");
  });

  test("gives the request id for anything unexpected", () => {
    const failure = describeFailure(httpError({ status: 500, requestId: "r-123" }), KNOWN, FIELDS);

    expect(failure.message).toContain("r-123");
  });

  test("says the server cannot be reached for a network failure", () => {
    expect(describeFailure({ kind: "network" }, KNOWN, FIELDS).message).toBe(NETWORK_MESSAGE);
  });
});

describe("httpErrorMessage", () => {
  test("asks to wait a moment for a 429 without Retry-After", () => {
    expect(httpErrorMessage(httpError({ status: 429 }))).toBe(
      "Too many requests from your account. Please try again in a moment.",
    );
  });
});

describe("fieldFailure", () => {
  test("is null when every check passed", () => {
    expect(fieldFailure({ email: null, password: null })).toBeNull();
  });

  test("keeps only the fields that failed", () => {
    expect(fieldFailure({ email: "Enter your email.", password: null })?.fields).toEqual({
      email: "Enter your email.",
    });
  });
});

describe("formatWait", () => {
  test.each([
    [1, "1 s"],
    [60, "60 s"],
    // Rounded up: never shows less time than is left.
    [61, "2 min"],
    [120, "2 min"],
    [1653, "28 min"],
    [3600, "60 min"],
    [3601, "1 h 1 min"],
    [14400, "4 h"],
    [86399, "24 h"],
  ])("shows %i seconds as %s", (seconds, expected) => {
    expect(formatWait(seconds)).toBe(expected);
  });
});
