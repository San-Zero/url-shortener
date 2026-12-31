// @vitest-environment jsdom
import { cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import type { ApiResult } from "../../api/client";
import type { RegisteredUser } from "./api";
import { RegisterPage } from "./RegisterPage";

const api = vi.hoisted(() => ({
  login: vi.fn<(email: string, password: string) => Promise<ApiResult<void>>>(),
  register: vi.fn<(email: string, password: string) => Promise<ApiResult<RegisteredUser>>>(),
}));

vi.mock("../../api/client", () => ({ login: api.login }));
vi.mock("./api", () => ({ register: api.register }));

function problem(status: number, type: string): ApiResult<never> {
  return {
    ok: false,
    error: {
      kind: "http",
      status,
      type,
      title: "",
      detail: "the backend’s own wording",
      requestId: null,
      retryAfterSeconds: null,
      fieldErrors: [],
    },
  };
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/register"]}>
      <RegisterPage />
    </MemoryRouter>,
  );
}

async function registerAs(email: string, password: string) {
  const user = userEvent.setup();
  await user.type(screen.getByLabelText("Email"), email);
  await user.type(screen.getByLabelText("Password"), password);
  await user.click(screen.getByRole("button", { name: "Register" }));
}

function alerts(): string[] {
  return screen.queryAllByRole("alert").map((element) => element.textContent ?? "");
}

beforeEach(() => {
  api.login.mockReset();
  api.register.mockReset();
});

afterEach(cleanup);

// There is no password reset yet (B-47), so this has to be said before the account exists.
test("warns that a lost password can't be recovered and links to the privacy page", () => {
  renderPage();

  expect(screen.getByText(/a lost password can't be recovered/)).toBeTruthy();
  expect(
    screen.getByRole("link", { name: "What we store and for how long" }).getAttribute("href"),
  ).toBe("/privacy");
});

test("refuses a password shorter than 15 characters without sending anything", async () => {
  renderPage();

  await registerAs("a@b.com", "a".repeat(14));

  expect(api.register).not.toHaveBeenCalled();
  expect(screen.getByText("Use at least 15 characters.")).toBeTruthy();
});

describe("after the account is created", () => {
  test("logs in with the same email and password", async () => {
    api.register.mockResolvedValue({ ok: true, data: { id: 1, email: "a@b.com" } });
    api.login.mockResolvedValue({ ok: true, data: undefined });
    renderPage();

    await registerAs("a@b.com", "correct-horse-battery");

    expect(api.login).toHaveBeenCalledWith("a@b.com", "correct-horse-battery");
  });

  test("says the account exists and links to log in when that login fails", async () => {
    api.register.mockResolvedValue({ ok: true, data: { id: 1, email: "a@b.com" } });
    api.login.mockResolvedValue({ ok: false, error: { kind: "network" } });
    renderPage();

    await registerAs("a@b.com", "correct-horse-battery");

    expect(screen.getByRole("status").textContent).toContain("Your account was created");
    expect(screen.getByRole("link", { name: "Log in" }).getAttribute("href")).toBe("/login");
    // The form is gone: sending it again would only answer "already exists".
    expect(screen.queryByRole("button", { name: "Register" })).toBeNull();
  });
});

describe("when the account is not created", () => {
  test.each([
    [
      409,
      "/problems/duplicate-email",
      "An account with this email already exists. Log in instead.",
    ],
    [403, "/problems/registration-closed", "Registration is temporarily closed."],
    [
      429,
      "/problems/registration-quota-exhausted",
      "The site can't take any more new accounts for now. Please try again later.",
    ],
  ])("shows the page’s own sentence for %i %s", async (status, type, message) => {
    api.register.mockResolvedValue(problem(status, type));
    renderPage();

    await registerAs("a@b.com", "correct-horse-battery");

    expect(alerts()).toEqual([message]);
    expect(api.login).not.toHaveBeenCalled();
  });

  // The page does not know the backend's list of common passwords: only the backend can refuse one.
  test("shows the backend's reason next to the password when it is too common", async () => {
    const reason = "password is too common; choose one that is harder to guess";
    api.register.mockResolvedValue({
      ok: false,
      error: {
        kind: "http",
        status: 400,
        type: "/problems/validation-error",
        title: "",
        detail: "",
        requestId: null,
        retryAfterSeconds: null,
        fieldErrors: [{ field: "password", detail: reason }],
      },
    });
    renderPage();

    await registerAs("a@b.com", "passwordpassword");

    expect(screen.getByText(reason)).toBeTruthy();
    expect(api.login).not.toHaveBeenCalled();
  });

  test("says the account may exist when no response came back, and suggests logging in first", async () => {
    api.register.mockResolvedValue({ ok: false, error: { kind: "network" } });
    renderPage();

    await registerAs("a@b.com", "correct-horse-battery");

    expect(alerts()[0]).toContain("can't tell whether your account was created");
    expect(api.login).not.toHaveBeenCalled();
  });
});
