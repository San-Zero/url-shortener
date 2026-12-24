// @vitest-environment jsdom
import { act, cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import type { ApiResult, HttpError } from "../../api/client";
import { LoginPage } from "./LoginPage";

const api = vi.hoisted(() => ({
  login: vi.fn<(email: string, password: string) => Promise<ApiResult<void>>>(),
}));

vi.mock("../../api/client", () => ({ login: api.login }));

function failure(error: Partial<HttpError>): ApiResult<void> {
  return {
    ok: false,
    error: {
      kind: "http",
      status: 400,
      type: "about:blank",
      title: "Bad Request",
      detail: null,
      requestId: null,
      retryAfterSeconds: null,
      fieldErrors: [],
      ...error,
    },
  };
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/login"]}>
      <LoginPage />
    </MemoryRouter>,
  );
}

async function logIn(user: ReturnType<typeof userEvent.setup>, email: string, password: string) {
  if (email !== "") {
    await user.type(screen.getByLabelText("Email"), email);
  }
  if (password !== "") {
    await user.type(screen.getByLabelText("Password"), password);
  }
  await user.click(screen.getByRole("button", { name: "Log in" }));
}

function alerts(): string[] {
  return screen.queryAllByRole("alert").map((element) => element.textContent ?? "");
}

beforeEach(() => {
  api.login.mockReset();
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

describe("before sending", () => {
  test("refuses empty fields without sending anything", async () => {
    renderPage();

    await logIn(userEvent.setup(), "", "");

    expect(api.login).not.toHaveBeenCalled();
    expect(screen.getByText("Enter your email.")).toBeTruthy();
    expect(screen.getByText("Enter your password.")).toBeTruthy();
    expect(screen.getByLabelText("Email").getAttribute("aria-invalid")).toBe("true");
  });

  test('sends an email the browser’s type="email" would refuse but the backend accepts', async () => {
    api.login.mockResolvedValue({ ok: true, data: undefined });
    renderPage();

    await logIn(userEvent.setup(), "café@x.com", "secret");

    expect(api.login).toHaveBeenCalledWith("café@x.com", "secret");
  });

  test("sends only once while the first request is still on its way", async () => {
    api.login.mockReturnValue(new Promise(() => {}));
    renderPage();
    const user = userEvent.setup();

    await logIn(user, "a@b.com", "secret");
    await user.click(screen.getByRole("button", { name: "Logging in…" }));

    expect(api.login).toHaveBeenCalledTimes(1);
  });
});

describe("after a failed login", () => {
  test("shows the page’s own sentence for wrong credentials, not the backend’s detail", async () => {
    api.login.mockResolvedValue(
      failure({
        status: 401,
        type: "/problems/invalid-credentials",
        detail: "Invalid email or password",
      }),
    );
    renderPage();

    await logIn(userEvent.setup(), "a@b.com", "wrong");

    expect(alerts()).toEqual(["Wrong email or password."]);
  });

  test("tells a suspended user why, and where to write if it is a mistake", async () => {
    api.login.mockResolvedValue(
      failure({
        status: 403,
        type: "/problems/account-suspended",
        detail: "This account has been suspended.",
      }),
    );
    renderPage();

    await logIn(userEvent.setup(), "a@b.com", "secret");

    expect(alerts()).toEqual([
      "This account has been suspended. If you think this is a mistake, write to abuse@sanzero.me.",
    ]);
  });

  test("shows a validation detail next to its field", async () => {
    api.login.mockResolvedValue(
      failure({
        type: "/problems/validation-error",
        fieldErrors: [{ field: "email", detail: "must be a well-formed email address" }],
      }),
    );
    renderPage();

    await logIn(userEvent.setup(), "a@b", "secret");

    const message = screen.getByText("must be a well-formed email address");
    expect(screen.getByLabelText("Email").getAttribute("aria-describedby")).toBe(message.id);
    expect(alerts()).toEqual([]);
  });

  test("counts down a 429 and refuses to send until it ends", async () => {
    // setTimeout stays real: Testing Library waits on it after every event, and a fake one never fires.
    vi.useFakeTimers({ toFake: ["Date", "setInterval", "clearInterval"] });
    api.login.mockResolvedValue(
      failure({ status: 429, title: "Too Many Requests", retryAfterSeconds: 30 }),
    );
    renderPage();
    await logIn(userEvent.setup(), "a@b.com", "secret");

    expect(alerts()).toEqual(["Too many attempts. Try again in 30 s."]);
    expect(screen.getByRole("button", { name: "Log in" })).toHaveProperty("disabled", true);

    act(() => vi.advanceTimersByTime(10_000));
    expect(alerts()).toEqual(["Too many attempts. Try again in 20 s."]);

    act(() => vi.advanceTimersByTime(20_000));
    expect(alerts()).toEqual([]);
    expect(screen.getByRole("button", { name: "Log in" })).toHaveProperty("disabled", false);
  });

  test("asks to wait a moment after a 429 without Retry-After, and lets the user retry", async () => {
    api.login.mockResolvedValue(failure({ status: 429 }));
    renderPage();

    await logIn(userEvent.setup(), "a@b.com", "secret");

    expect(alerts()).toEqual(["Too many attempts. Please wait a moment and try again."]);
    expect(screen.getByRole("button", { name: "Log in" })).toHaveProperty("disabled", false);
  });

  test("says the server cannot be reached when no response came back", async () => {
    api.login.mockResolvedValue({ ok: false, error: { kind: "network" } });
    renderPage();

    await logIn(userEvent.setup(), "a@b.com", "secret");

    expect(alerts()).toEqual(["Can't reach the server. Please try again in a moment."]);
  });

  test("gives the request id for an unexpected error", async () => {
    api.login.mockResolvedValue(failure({ status: 500, requestId: "r-123" }));
    renderPage();

    await logIn(userEvent.setup(), "a@b.com", "secret");

    expect(alerts()[0]).toContain("request ID r-123");
  });
});
