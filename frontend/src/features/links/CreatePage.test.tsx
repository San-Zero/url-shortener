// @vitest-environment jsdom
import { act, cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import type { ApiResult, HttpError, SessionSnapshot } from "../../api/client";
import { formatDateTime } from "../shared/formatDateTime";
import { dismissAllToasts } from "../shared/toasts";
import { Toasts } from "../shared/Toasts";
import type { CreatedUrl, CreateUrlRequest } from "./api";
import { CreatePage } from "./CreatePage";

// Stands in for src/api's login state, so a test can log out "in another tab".
const session = vi.hoisted(() => {
  let state: SessionSnapshot = "loggedOut";
  const listeners = new Set<() => void>();
  return {
    getSessionState: () => state,
    subscribe(listener: () => void) {
      listeners.add(listener);
      return () => {
        listeners.delete(listener);
      };
    },
    set(next: SessionSnapshot) {
      state = next;
      for (const listener of listeners) {
        listener();
      }
    },
  };
});

const api = vi.hoisted(() => ({
  createUrl: vi.fn<(request: CreateUrlRequest) => Promise<ApiResult<CreatedUrl>>>(),
}));

vi.mock("../../api/client", () => ({
  getSessionState: session.getSessionState,
  subscribe: session.subscribe,
  shortLinkUrl: (code: string) => `https://sho.rt/${code}`,
}));
vi.mock("./api", () => ({ createUrl: api.createUrl }));

const NOW = "2026-12-19T10:00:00.000Z";

function created(overrides: Partial<CreatedUrl> = {}): ApiResult<CreatedUrl> {
  return {
    ok: true,
    data: {
      shortCode: "dk",
      originalUrl: "https://example.com/a",
      customAlias: null,
      expiresAt: null,
      ...overrides,
    },
  };
}

function failure(error: Partial<HttpError>): ApiResult<CreatedUrl> {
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

function renderPage(state: SessionSnapshot) {
  session.set(state);
  render(
    <MemoryRouter>
      <CreatePage />
      <Toasts />
    </MemoryRouter>,
  );
}

// The expiry is a Base UI Select, not a native <select>: open it, then pick the option.
async function chooseExpiry(user: ReturnType<typeof userEvent.setup>, label: string) {
  await user.click(screen.getByLabelText("Expires after"));
  await user.click(await screen.findByRole("option", { name: label }));
}

type Input = { url?: string; alias?: string; expiry?: string };

async function create(user: ReturnType<typeof userEvent.setup>, { url, alias, expiry }: Input) {
  if (url) {
    await user.type(screen.getByLabelText("Long URL"), url);
  }
  if (alias) {
    await user.type(screen.getByLabelText("Alias (optional)"), alias);
  }
  if (expiry) {
    await chooseExpiry(user, expiry);
  }
  await user.click(screen.getByRole("button", { name: "Create" }));
}

// The JSON that would go on the wire: a field left undefined is not in it.
function sentJson(): string {
  return JSON.stringify(api.createUrl.mock.calls[0][0]);
}

function alerts(): string[] {
  return screen.queryAllByRole("alert").map((element) => element.textContent ?? "");
}

beforeEach(() => {
  api.createUrl.mockReset();
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  dismissAllToasts();
});

describe("what is sent", () => {
  test("without a login, asks only for the URL and sends nothing else", async () => {
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedOut");

    expect(screen.queryByLabelText("Alias (optional)")).toBeNull();
    expect(screen.queryByLabelText("Expires after")).toBeNull();
    expect(screen.getByRole("link", { name: "Log in" }).getAttribute("href")).toBe("/login");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(sentJson()).toBe('{"originalUrl":"https://example.com/a"}');
  });

  test("with a login, sends the alias and the chosen length counted from now", async () => {
    vi.useFakeTimers({ toFake: ["Date"] });
    vi.setSystemTime(new Date(NOW));
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedIn");

    await create(userEvent.setup(), {
      url: "https://example.com/a",
      alias: "my-trip",
      expiry: "7 days",
    });

    expect(sentJson()).toBe(
      '{"originalUrl":"https://example.com/a","customAlias":"my-trip","expiresAt":"2026-12-26T10:00:00.000Z"}',
    );
  });

  test("sends no alias when it is empty and no expiresAt for Never", async () => {
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a", expiry: "Never" });

    expect(sentJson()).toBe('{"originalUrl":"https://example.com/a"}');
  });

  test("sends 364 days for 1 year, short of the backend’s limit of one calendar year", async () => {
    vi.useFakeTimers({ toFake: ["Date"] });
    vi.setSystemTime(new Date(NOW));
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a", expiry: "1 year" });

    expect(api.createUrl.mock.calls[0][0].expiresAt).toBe("2027-12-18T10:00:00.000Z");
  });

  test("refuses an empty URL without sending anything", async () => {
    renderPage("loggedIn");

    await create(userEvent.setup(), {});

    expect(api.createUrl).not.toHaveBeenCalled();
    expect(screen.getByText("Enter the URL to shorten.")).toBeTruthy();
    expect(screen.getByLabelText("Long URL").getAttribute("aria-invalid")).toBe("true");
  });

  test.each([
    ["my trip", "Use only letters, digits, hyphens (-) and underscores (_)."],
    ["café", "Use only letters, digits, hyphens (-) and underscores (_)."],
    ["a".repeat(51), "Use an alias of at most 50 characters."],
  ])("refuses the alias %s as the backend would, without sending it", async (alias, message) => {
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a", alias });

    expect(api.createUrl).not.toHaveBeenCalled();
    expect(screen.getByText(message)).toBeTruthy();
  });

  test("sends an alias of exactly 50 characters", async () => {
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a", alias: "a".repeat(50) });

    expect(api.createUrl.mock.calls[0][0].customAlias).toBe("a".repeat(50));
  });

  test("drops the alias and the expiry when the login ends before sending", async () => {
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedIn");
    const user = userEvent.setup();
    await user.type(screen.getByLabelText("Long URL"), "https://example.com/a");
    await user.type(screen.getByLabelText("Alias (optional)"), "my-trip");
    await chooseExpiry(user, "7 days");

    act(() => session.set("loggedOut"));
    await user.click(screen.getByRole("button", { name: "Create" }));

    expect(sentJson()).toBe('{"originalUrl":"https://example.com/a"}');
  });
});

describe("after a link is created", () => {
  test("shows the alias as the short link and the expiry the backend stored, and clears the form", async () => {
    // The backend's value, not the 7 days chosen: an anonymous link's lifetime is shortened there.
    const stored = "2026-12-20T04:00:00Z";
    api.createUrl.mockResolvedValue(created({ customAlias: "my-trip", expiresAt: stored }));
    renderPage("loggedIn");

    await create(userEvent.setup(), {
      url: "https://example.com/a",
      alias: "my-trip",
      expiry: "7 days",
    });

    const link = screen.getByRole("link", { name: "sho.rt/my-trip" });
    expect(link.getAttribute("href")).toBe("https://sho.rt/my-trip");
    expect(screen.getByText(`Expires ${formatDateTime(stored)}.`)).toBeTruthy();
    expect(screen.getByLabelText("Long URL")).toHaveProperty("value", "");
    expect(screen.getByLabelText("Alias (optional)")).toHaveProperty("value", "");
    // The trigger button shows the chosen label (its icon carries a hidden "▼" of its own).
    expect(
      screen.getByLabelText("Expires after").querySelector('[data-slot="select-value"]')
        ?.textContent,
    ).toBe("Never");
  });

  test("shows the generated code when there is no alias, and a link that never expires", async () => {
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(screen.getByRole("link", { name: "sho.rt/dk" })).toBeTruthy();
    expect(screen.getByText("Never expires.")).toBeTruthy();
  });

  test("copies the full short URL, scheme included", async () => {
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedOut");
    const user = userEvent.setup();
    await create(user, { url: "https://example.com/a" });

    await user.click(screen.getByRole("button", { name: "Copy sho.rt/dk" }));

    expect(await navigator.clipboard.readText()).toBe("https://sho.rt/dk");
    expect(screen.getByRole("status").textContent).toBe(" Copied");
    // The button's icon turns into a check (Tabler names its SVGs by icon).
    expect(
      screen.getByRole("button", { name: "Copy sho.rt/dk" }).querySelector(".tabler-icon-check"),
    ).not.toBeNull();
  });

  test("asks the user to copy by hand when the browser refuses", async () => {
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedOut");
    const user = userEvent.setup();
    await create(user, { url: "https://example.com/a" });
    vi.spyOn(navigator.clipboard, "writeText").mockRejectedValueOnce(
      new DOMException("denied", "NotAllowedError"),
    );

    await user.click(screen.getByRole("button", { name: "Copy sho.rt/dk" }));

    expect(alerts()).toEqual(["Couldn't copy sho.rt/dk. Select the link and copy it yourself."]);
    expect(screen.getByRole("status").textContent).toBe("");
  });

  test("removes that request once a copy of the same link succeeds", async () => {
    api.createUrl.mockResolvedValue(created());
    renderPage("loggedOut");
    const user = userEvent.setup();
    await create(user, { url: "https://example.com/a" });
    vi.spyOn(navigator.clipboard, "writeText").mockRejectedValueOnce(
      new DOMException("denied", "NotAllowedError"),
    );
    await user.click(screen.getByRole("button", { name: "Copy sho.rt/dk" }));

    await user.click(screen.getByRole("button", { name: "Copy sho.rt/dk" }));

    expect(alerts()).toEqual([]);
    expect(screen.getByRole("status").textContent).toBe(" Copied");
  });
});

describe("when the outcome is unknown", () => {
  test("with a login, says the link may exist, points to My links and keeps the input", async () => {
    api.createUrl.mockResolvedValue({ ok: false, error: { kind: "network" } });
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a", alias: "my-trip" });

    expect(alerts()).toEqual([
      "Can't reach the server, so we can't tell whether your link was created. Check My links before trying again.",
    ]);
    expect(screen.getByRole("link", { name: "My links" }).getAttribute("href")).toBe("/links");
    expect(screen.getByLabelText("Alias (optional)")).toHaveProperty("value", "my-trip");
  });

  test("without a login, warns that trying again may create a second link", async () => {
    api.createUrl.mockResolvedValue({ ok: false, error: { kind: "network" } });
    renderPage("loggedOut");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(alerts()).toEqual([
      "Can't reach the server, so we can't tell whether your link was created. Trying again may create a second link.",
    ]);
    expect(screen.getByLabelText("Long URL")).toHaveProperty("value", "https://example.com/a");
  });

  test("says a taken alias may be the user’s own link when the last attempt with it got no answer", async () => {
    api.createUrl
      .mockResolvedValueOnce({ ok: false, error: { kind: "network" } })
      .mockResolvedValueOnce(failure({ status: 409, type: "/problems/duplicate-alias" }));
    renderPage("loggedIn");
    const user = userEvent.setup();

    await create(user, { url: "https://example.com/a", alias: "my-trip" });
    await user.click(screen.getByRole("button", { name: "Create" }));

    expect(alerts()).toEqual([]);
    expect(
      screen.getByText(
        "This alias is taken, possibly by the link your last attempt created. Check My links.",
      ),
    ).toBeTruthy();
  });

  test("says a taken alias is taken when the last attempt was for another alias", async () => {
    api.createUrl
      .mockResolvedValueOnce({ ok: false, error: { kind: "network" } })
      .mockResolvedValueOnce(failure({ status: 409, type: "/problems/duplicate-alias" }));
    renderPage("loggedIn");
    const user = userEvent.setup();

    await create(user, { url: "https://example.com/a", alias: "my-trip" });
    await user.clear(screen.getByLabelText("Alias (optional)"));
    await create(user, { alias: "other" });

    expect(screen.getByText("This alias is already taken. Choose another one.")).toBeTruthy();
  });
});

describe("other failures", () => {
  test("says a taken alias is taken", async () => {
    api.createUrl.mockResolvedValue(failure({ status: 409, type: "/problems/duplicate-alias" }));
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a", alias: "my-trip" });

    expect(screen.getByText("This alias is already taken. Choose another one.")).toBeTruthy();
    expect(screen.getByLabelText("Alias (optional)").getAttribute("aria-invalid")).toBe("true");
  });

  test("says a reserved alias is reserved, next to the alias", async () => {
    api.createUrl.mockResolvedValue(failure({ status: 400, type: "/problems/invalid-alias" }));
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a", alias: "api" });

    expect(screen.getByText("This alias is reserved. Choose another one.")).toBeTruthy();
  });

  test("asks for a login when the backend takes no anonymous links", async () => {
    api.createUrl.mockResolvedValue(failure({ status: 401, title: "Unauthorized" }));
    renderPage("loggedOut");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(alerts()).toEqual([
      "Creating links without logging in is not available right now. Please log in.",
    ]);
  });

  test("says the site-wide anonymous quota is used up", async () => {
    api.createUrl.mockResolvedValue(
      failure({ status: 429, type: "/problems/anonymous-quota-exhausted" }),
    );
    renderPage("loggedOut");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(alerts()).toEqual([
      "Too many links have been created without logging in for now. Log in to create one, or try again later.",
    ]);
    expect(screen.getByRole("button", { name: "Create" })).toHaveProperty("disabled", false);
  });

  test("shows the backend’s word on the expiry next to the expiry", async () => {
    api.createUrl.mockResolvedValue(
      failure({
        type: "/problems/validation-error",
        fieldErrors: [{ field: "expiresAt", detail: "expiresAt must be a future date and time" }],
      }),
    );
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a", expiry: "1 hour" });

    expect(alerts()).toEqual([]);
    expect(screen.getByText("expiresAt must be a future date and time")).toBeTruthy();
    expect(screen.getByLabelText("Expires after").getAttribute("aria-invalid")).toBe("true");
  });

  test("shows a wait of over a minute in minutes, rounded up", async () => {
    vi.useFakeTimers({ toFake: ["Date", "setInterval", "clearInterval"] });
    api.createUrl.mockResolvedValue(
      failure({ status: 429, title: "Too Many Requests", retryAfterSeconds: 1653 }),
    );
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(alerts()).toEqual(["Too many attempts. Try again in 28 min."]);
  });

  test("says the account's daily limit is reached and how long to wait, until the wait is over", async () => {
    vi.useFakeTimers({ toFake: ["Date", "setInterval", "clearInterval"] });
    api.createUrl.mockResolvedValue(
      failure({
        status: 429,
        type: "/problems/daily-link-limit-reached",
        retryAfterSeconds: 18_720,
      }),
    );
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(alerts()).toEqual([
      "You have created as many links as one account can in 24 hours. Try again in 5 h 12 min.",
    ]);
    expect(screen.getByRole("button", { name: "Create" })).toHaveProperty("disabled", true);

    act(() => vi.advanceTimersByTime(18_720_000));

    expect(alerts()).toEqual([]);
    expect(screen.getByRole("button", { name: "Create" })).toHaveProperty("disabled", false);
  });

  test("counts down a 429 and refuses to send until it is over", async () => {
    vi.useFakeTimers({ toFake: ["Date", "setInterval", "clearInterval"] });
    api.createUrl.mockResolvedValue(
      failure({ status: 429, title: "Too Many Requests", retryAfterSeconds: 6 }),
    );
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(alerts()).toEqual(["Too many attempts. Try again in 6 s."]);
    expect(screen.getByRole("button", { name: "Create" })).toHaveProperty("disabled", true);

    act(() => vi.advanceTimersByTime(6_000));
    expect(alerts()).toEqual([]);
    expect(screen.getByRole("button", { name: "Create" })).toHaveProperty("disabled", false);
  });

  test("says the login has ended", async () => {
    api.createUrl.mockResolvedValue({ ok: false, error: { kind: "loggedOut" } });
    renderPage("loggedIn");

    await create(userEvent.setup(), { url: "https://example.com/a" });

    expect(alerts()).toEqual(["Your login has ended. Please log in again."]);
  });
});
