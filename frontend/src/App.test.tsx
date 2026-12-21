// @vitest-environment jsdom
import { act, cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, useNavigate } from "react-router";
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import type { ApiResult, SessionSnapshot } from "./api/client";
import App from "./App";
import { dismissAllToasts } from "./features/shared/toasts";

// Stands in for src/api's login state: each test sets the state and decides when it changes,
// the way a login, a logout in another tab or a refresh would.
const session = vi.hoisted(() => {
  let state: SessionSnapshot = "loading";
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
    restoreSession: vi.fn(async () => state),
    logout: vi.fn<() => Promise<ApiResult<void>>>(),
  };
});

vi.mock("./api/client", () => ({
  getUserEmail: () => "a@example.com",
  getSessionState: session.getSessionState,
  subscribe: session.subscribe,
  restoreSession: session.restoreSession,
  logout: session.logout,
}));

// The list and stats pages ask the API as soon as they show; these tests are about the guards.
vi.mock("./features/links/api", () => ({ listUrls: () => new Promise(() => {}) }));
vi.mock("./features/stats/api", () => ({ getUrlStats: () => new Promise(() => {}) }));

function renderAt(path: string, state: SessionSnapshot) {
  session.set(state);
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  );
}

// What a login, a logout or a refresh does to the page: the state changes and React re-renders.
function changeStateTo(next: SessionSnapshot) {
  act(() => session.set(next));
}

// The browser's Back button.
function BackButton() {
  const navigate = useNavigate();
  return (
    <button type="button" onClick={() => navigate(-1)}>
      Back
    </button>
  );
}

function heading(): string | null {
  return screen.getByRole("heading", { level: 1 }).textContent;
}

beforeEach(() => {
  session.restoreSession.mockClear();
  session.logout.mockReset();
});

afterEach(() => {
  cleanup();
  dismissAllToasts();
});

describe("before the login is known", () => {
  test("shows only the loading screen, never the login page", () => {
    renderAt("/links", "loading");

    expect(screen.getByText("Loading…")).toBeTruthy();
    expect(screen.queryByRole("heading")).toBeNull();
  });

  test("offers a retry when the server cannot be reached, without sending the user to log in", async () => {
    renderAt("/links", "unavailable");

    expect(heading()).toBe("Can't reach the server");
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(session.restoreSession).toHaveBeenCalledTimes(1);
  });
});

describe("guards", () => {
  test("send a logged-out visitor to log in, then back to the page they were going to", () => {
    renderAt("/links/abc/stats", "loggedOut");
    expect(heading()).toBe("Log in");

    changeStateTo("loggedIn");

    expect(heading()).toBe("Stats for abc");
  });

  test("go to my links after a login that started on the login page", () => {
    renderAt("/login", "loggedOut");

    changeStateTo("loggedIn");

    expect(heading()).toBe("My links");
  });

  test("leave a page that needs a login as soon as the login ends elsewhere", () => {
    renderAt("/links", "loggedIn");
    expect(heading()).toBe("My links");

    changeStateTo("loggedOut");

    expect(heading()).toBe("Log in");
  });

  test("leave the login page out of the history, so Back after a login does not return to it", async () => {
    session.set("loggedOut");
    render(
      <MemoryRouter initialEntries={["/", "/links/abc/stats"]} initialIndex={1}>
        <App />
        <BackButton />
      </MemoryRouter>,
    );
    changeStateTo("loggedIn");
    expect(heading()).toBe("Stats for abc");

    await userEvent.click(screen.getByRole("button", { name: "Back" }));

    expect(heading()).toBe("Create a short link");
  });

  test.each(["/login", "/register"])("keep a logged-in user away from %s", (path) => {
    renderAt(path, "loggedIn");

    expect(heading()).toBe("My links");
  });
});

describe("pages open to everyone", () => {
  test.each<SessionSnapshot>(["loggedIn", "loggedOut"])("the create page, when %s", (state) => {
    renderAt("/", state);

    expect(heading()).toBe("Create a short link");
  });

  test("an unknown path shows not found", () => {
    renderAt("/no/such/page", "loggedOut");

    expect(heading()).toBe("Page not found");
  });
});

describe("footer", () => {
  test.each<[string, SessionSnapshot]>([
    ["/", "loggedOut"],
    ["/links", "loggedIn"],
    ["/links", "unavailable"],
  ])("tells where to report abuse and security issues, on %s when %s", (path, state) => {
    renderAt(path, state);

    expect(screen.getByRole("link", { name: "abuse@sanzero.me" }).getAttribute("href")).toBe(
      "mailto:abuse@sanzero.me",
    );
    expect(screen.getByRole("link", { name: "security@sanzero.me" }).getAttribute("href")).toBe(
      "mailto:security@sanzero.me",
    );
  });
});

describe("navigation bar", () => {
  test("shows who is logged in, and nothing of the kind when logged out", () => {
    renderAt("/", "loggedIn");
    expect(screen.getByText("a@example.com")).toBeTruthy();

    changeStateTo("loggedOut");

    expect(screen.queryByText("a@example.com")).toBeNull();
  });
});

describe("log out", () => {
  const STILL_LOGGED_IN = "You are still logged in";

  test("leaves the page that needs a login once the server has logged out", async () => {
    session.logout.mockImplementation(async () => {
      session.set("loggedOut");
      return { ok: true, data: undefined };
    });
    renderAt("/links", "loggedIn");

    await userEvent.click(screen.getByRole("button", { name: "Log out" }));

    expect(session.logout).toHaveBeenCalledTimes(1);
    expect(heading()).toBe("Log in");
  });

  test("says the user is still logged in when the logout failed, and stays on the page", async () => {
    session.logout.mockResolvedValue({ ok: false, error: { kind: "network" } });
    renderAt("/links", "loggedIn");

    await userEvent.click(screen.getByRole("button", { name: "Log out" }));

    expect(screen.getByRole("alert").textContent).toContain(STILL_LOGGED_IN);
    expect(heading()).toBe("My links");
  });

  test("closes that message with its Dismiss button, and keeps one message after a second failure", async () => {
    session.logout.mockResolvedValue({ ok: false, error: { kind: "network" } });
    renderAt("/", "loggedIn");
    await userEvent.click(screen.getByRole("button", { name: "Log out" }));
    await userEvent.click(screen.getByRole("button", { name: "Log out" }));

    expect(screen.getAllByRole("alert")).toHaveLength(1);
    await userEvent.click(screen.getByRole("button", { name: "Dismiss" }));

    expect(screen.queryByRole("alert")).toBeNull();
  });

  test("drops that message once a logout in another tab has logged this one out", async () => {
    session.logout.mockResolvedValue({ ok: false, error: { kind: "network" } });
    renderAt("/", "loggedIn");
    await userEvent.click(screen.getByRole("button", { name: "Log out" }));

    changeStateTo("loggedOut");

    expect(screen.queryByText(STILL_LOGGED_IN, { exact: false })).toBeNull();
  });
});
