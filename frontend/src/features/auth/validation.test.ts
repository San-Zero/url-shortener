import { describe, expect, test } from "vitest";
import { checkEmail, checkNewEmail, checkNewPassword, checkPassword } from "./validation";

// Every "accepts" case here is a value the backend accepts too: refusing it would block a user
// before any request, so no error would ever reach a log.
describe("checkEmail", () => {
  test.each(["a@b", "name@example.com", "café@x.com", '"a b"@x.com', '"a@b"@x.com'])(
    "accepts %s, as the backend does",
    (value) => {
      expect(checkEmail(value)).toBeNull();
    },
  );

  test.each(["", "name", "@example.com", "name@"])("refuses %j", (value) => {
    expect(checkEmail(value)).not.toBeNull();
  });

  test("has no length limit, since the login request has none", () => {
    expect(checkEmail(`${"a".repeat(300)}@x.com`)).toBeNull();
  });
});

describe("checkNewEmail", () => {
  test("accepts 255 characters and refuses 256, like @Size(max = 255)", () => {
    const domain = "@x.com";
    expect(checkNewEmail("a".repeat(255 - domain.length) + domain)).toBeNull();
    expect(checkNewEmail("a".repeat(256 - domain.length) + domain)).not.toBeNull();
  });

  test("still checks the shape", () => {
    expect(checkNewEmail("name")).not.toBeNull();
  });
});

describe("checkPassword", () => {
  test("refuses only an empty password", () => {
    expect(checkPassword("")).not.toBeNull();
    expect(checkPassword("x")).toBeNull();
  });
});

describe("checkNewPassword", () => {
  test("accepts 8 characters and refuses 7", () => {
    expect(checkNewPassword("12345678")).toBeNull();
    expect(checkNewPassword("1234567")).not.toBeNull();
  });

  test("counts characters, not UTF-16 units: four emoji are four characters", () => {
    expect("😀😀😀😀".length).toBe(8);
    expect(checkNewPassword("😀😀😀😀")).not.toBeNull();
  });

  test("counts after NFKC, like the backend: four ligatures become eight characters", () => {
    expect(checkNewPassword("ﬁﬁﬁﬁ")).toBeNull();
  });

  test("accepts 72 UTF-8 bytes and refuses 73", () => {
    // 'é' is two bytes in UTF-8.
    expect(checkNewPassword("é".repeat(36))).toBeNull();
    expect(checkNewPassword("é".repeat(36) + "a")).not.toBeNull();
  });
});
