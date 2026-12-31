// @vitest-environment jsdom
import { act, cleanup, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes, useNavigate } from "react-router";
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import type { ApiResult } from "../../api/client";
import type { SortDirection, UrlPage, UrlSummary } from "./api";
import { dismissAllToasts } from "../shared/toasts";
import { Toasts } from "../shared/Toasts";
import { LinksPage } from "./LinksPage";

const api = vi.hoisted(() => ({
  listUrls: vi.fn<(page: number, direction: SortDirection) => Promise<ApiResult<UrlPage>>>(),
  deactivateUrl: vi.fn<(shortCode: string) => Promise<ApiResult<void>>>(),
}));

vi.mock("../../api/client", () => ({ shortLinkUrl: (code: string) => `https://sho.rt/${code}` }));
vi.mock("./api", () => ({ listUrls: api.listUrls, deactivateUrl: api.deactivateUrl }));

function link(overrides: Partial<UrlSummary>): UrlSummary {
  return {
    shortCode: "abc",
    originalUrl: "https://example.com/a",
    customAlias: null,
    createdAt: "2026-12-01T00:00:00Z",
    expiresAt: null,
    active: true,
    ...overrides,
  };
}

function pageOf(items: UrlSummary[], page = 0, total = items.length): ApiResult<UrlPage> {
  return { ok: true, data: { items, page, size: 20, total, totalPages: Math.ceil(total / 20) } };
}

const TOO_MANY_REQUESTS: ApiResult<never> = {
  ok: false,
  error: {
    kind: "http",
    status: 429,
    type: "about:blank",
    title: "Too Many Requests",
    detail: null,
    requestId: "rid-1",
    retryAfterSeconds: 1,
    fieldErrors: [],
  },
};

function BackButton() {
  const navigate = useNavigate();
  return (
    <button type="button" onClick={() => navigate(-1)}>
      Back
    </button>
  );
}

function renderAt(path: string) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/links" element={<LinksPage />} />
        <Route
          path="/links/:code/stats"
          element={
            <>
              <h1>Stats</h1>
              <BackButton />
            </>
          }
        />
      </Routes>
      <Toasts />
    </MemoryRouter>,
  );
}

function rowCells(name: string): string[] {
  const row = screen.getByRole("link", { name }).closest("tr");
  return within(row!)
    .getAllByRole("cell")
    .map((cell) => cell.textContent ?? "");
}

beforeEach(() => {
  api.listUrls.mockReset();
  api.deactivateUrl.mockReset();
});

afterEach(() => {
  cleanup();
  dismissAllToasts();
});

describe("the query string", () => {
  test("asks for the first page, newest first, by default", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})]));
    renderAt("/links");

    await screen.findByRole("table");
    expect(api.listUrls).toHaveBeenCalledWith(0, "desc");
  });

  test("asks for the page and order the URL names", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 2, 60));
    renderAt("/links?page=3&direction=asc");

    await screen.findByRole("table");
    expect(api.listUrls).toHaveBeenCalledWith(2, "asc");
  });

  test("falls back to the defaults for values the API would refuse", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})]));
    renderAt("/links?page=-1&direction=sideways");

    await screen.findByRole("table");
    expect(api.listUrls).toHaveBeenCalledWith(0, "desc");
  });

  test("returns to the same page with Back after opening a link’s stats", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 2, 60));
    renderAt("/links?page=3");
    const user = userEvent.setup();

    await user.click(await screen.findByRole("link", { name: "Stats for abc" }));
    await user.click(screen.getByRole("button", { name: "Back" }));

    await screen.findByRole("table");
    expect(api.listUrls).toHaveBeenLastCalledWith(2, "desc");
  });
});

describe("the list", () => {
  test("shows each link with its status, in the order the redirect checks them", async () => {
    api.listUrls.mockResolvedValue(
      pageOf([
        link({ shortCode: "live" }),
        link({ shortCode: "old", expiresAt: "2000-01-01T00:00:00Z" }),
        link({ shortCode: "off", active: false, expiresAt: "2000-01-01T00:00:00Z" }),
      ]),
    );
    renderAt("/links");

    await screen.findByRole("table");
    expect(rowCells("sho.rt/live")[4]).toBe("Active");
    expect(rowCells("sho.rt/old")[4]).toBe("Expired");
    expect(rowCells("sho.rt/off")[4]).toBe("Deactivated");
  });

  test("shows the alias as the short link when there is one, and Never for no expiry", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc", customAlias: "my-alias" })]));
    renderAt("/links");

    await screen.findByRole("table");
    // The text leaves out the scheme; the link does not.
    expect(screen.getByRole("link", { name: "sho.rt/my-alias" }).getAttribute("href")).toBe(
      "https://sho.rt/my-alias",
    );
    const cells = rowCells("sho.rt/my-alias");
    expect(cells[3]).toBe("Never");
    // Stats always go by the short code: it never changes.
    expect(screen.getByRole("link", { name: "Stats for my-alias" }).getAttribute("href")).toBe(
      "/links/abc/stats",
    );
  });

  test("copies each row’s own full short URL", async () => {
    api.listUrls.mockResolvedValue(
      pageOf([link({ shortCode: "abc" }), link({ shortCode: "def", customAlias: "trip" })]),
    );
    renderAt("/links");
    const user = userEvent.setup();

    await user.click(await screen.findByRole("button", { name: "Copy sho.rt/trip" }));

    expect(await navigator.clipboard.readText()).toBe("https://sho.rt/trip");
  });

  test("links to the next page, and to no previous one from the first", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 0, 45));
    renderAt("/links?direction=asc");

    await screen.findByText("Page 1 of 3");
    expect(screen.getByRole("link", { name: "Next" }).getAttribute("href")).toBe(
      "/links?page=2&direction=asc",
    );
    expect(screen.queryByRole("link", { name: "Previous" })).toBeNull();
  });

  test("links to the previous page, and to no next one from the last", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 2, 45));
    renderAt("/links?page=3");

    await screen.findByText("Page 3 of 3");
    expect(screen.getByRole("link", { name: "Previous" }).getAttribute("href")).toBe(
      "/links?page=2",
    );
    expect(screen.queryByRole("link", { name: "Next" })).toBeNull();
  });

  test("starts again from the first page when the order changes", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 2, 60));
    renderAt("/links?page=3");

    expect(
      (await screen.findByRole("link", { name: "Show oldest first" })).getAttribute("href"),
    ).toBe("/links?direction=asc");
  });

  test("says there are no links yet, and links to the create page", async () => {
    api.listUrls.mockResolvedValue(pageOf([]));
    renderAt("/links");

    expect(await screen.findByText("You have no links yet.", { exact: false })).toBeTruthy();
    expect(screen.getByRole("link", { name: "Create a short link" }).getAttribute("href")).toBe(
      "/",
    );
  });

  test("offers the first page when the URL points past the last one", async () => {
    api.listUrls.mockResolvedValue(pageOf([], 9, 3));
    renderAt("/links?page=10");

    expect(await screen.findByText("No links on this page.", { exact: false })).toBeTruthy();
    expect(screen.getByRole("link", { name: "Go to the first page" }).getAttribute("href")).toBe(
      "/links",
    );
  });
});

describe("failures", () => {
  test("says the server cannot be reached, and asks again on Try again", async () => {
    api.listUrls.mockResolvedValueOnce({ ok: false, error: { kind: "network" } });
    api.listUrls.mockResolvedValueOnce(pageOf([link({})]));
    renderAt("/links");

    expect((await screen.findByRole("alert")).textContent).toBe(
      "Can't reach the server. Please try again in a moment.",
    );
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));

    await screen.findByRole("table");
    expect(api.listUrls).toHaveBeenCalledTimes(2);
  });

  test("on a 429 says how long to wait, not that we failed", async () => {
    api.listUrls.mockResolvedValue(TOO_MANY_REQUESTS);
    renderAt("/links");

    expect((await screen.findByRole("alert")).textContent).toBe(
      "Too many requests from your account. Please try again in 1 s.",
    );
    expect(screen.getByRole("button", { name: "Try again" })).toBeTruthy();
  });

  test("shows Loading, not the previous order’s links, while the next order is on its way", async () => {
    api.listUrls.mockResolvedValueOnce(pageOf([link({ shortCode: "first" })]));
    api.listUrls.mockReturnValueOnce(new Promise(() => {}));
    renderAt("/links");
    await screen.findByRole("link", { name: "sho.rt/first" });

    await userEvent.click(screen.getByRole("link", { name: "Show oldest first" }));

    expect(screen.getByText("Loading your links…")).toBeTruthy();
    expect(screen.queryByRole("link", { name: "sho.rt/first" })).toBeNull();
  });

  test("never shows the answer to an earlier, slower request", async () => {
    let answerFirst: (result: ApiResult<UrlPage>) => void = () => {};
    api.listUrls.mockReturnValueOnce(new Promise((resolve) => (answerFirst = resolve)));
    api.listUrls.mockResolvedValueOnce(pageOf([link({ shortCode: "second" })]));
    renderAt("/links");

    // The order link shows while the first request is still on its way.
    await userEvent.click(screen.getByRole("link", { name: "Show oldest first" }));
    await screen.findByRole("link", { name: "sho.rt/second" });
    await act(async () => answerFirst(pageOf([link({ shortCode: "first" })])));

    expect(screen.getByRole("link", { name: "sho.rt/second" })).toBeTruthy();
    expect(screen.queryByRole("link", { name: "sho.rt/first" })).toBeNull();
  });
});

describe("deactivating", () => {
  const PAST = "2020-01-01T00:00:00Z";

  function deactivateButton(name: string) {
    return screen.queryByRole("button", { name: `Deactivate ${name}` });
  }

  async function askToDeactivate(name: string) {
    await userEvent.click(deactivateButton(name)!);
  }

  test("is offered for active and expired links, not for deactivated ones", async () => {
    api.listUrls.mockResolvedValue(
      pageOf([
        link({ shortCode: "live" }),
        link({ shortCode: "old", expiresAt: PAST }),
        link({ shortCode: "gone", active: false }),
      ]),
    );
    renderAt("/links");
    await screen.findByRole("table");

    expect(deactivateButton("live")).toBeTruthy();
    expect(deactivateButton("old")).toBeTruthy();
    expect(deactivateButton("gone")).toBeNull();
  });

  test("asks first, with the focus on Cancel, and sends nothing until confirmed", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc" })]));
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("abc");

    expect(screen.getByText(/^Deactivate abc\? This cannot be undone/)).toBeTruthy();
    expect(document.activeElement).toBe(screen.getByRole("button", { name: "Cancel" }));
    expect(api.deactivateUrl).not.toHaveBeenCalled();
  });

  test("goes back to the button on Cancel, without sending anything", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc" })]));
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("abc");
    await userEvent.click(screen.getByRole("button", { name: "Cancel" }));

    expect(deactivateButton("abc")).toBeTruthy();
    expect(api.deactivateUrl).not.toHaveBeenCalled();
  });

  test("sends the short code, even for a link shown by its alias", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc", customAlias: "my-trip" })]));
    api.deactivateUrl.mockResolvedValue({ ok: true, data: undefined });
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("my-trip");
    expect(screen.getByText(/^Deactivate my-trip\?/)).toBeTruthy();
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));

    expect(api.deactivateUrl).toHaveBeenCalledWith("abc");
  });

  test("shows the row as deactivated after the 204, without asking for the list again", async () => {
    let answer: (result: ApiResult<void>) => void = () => {};
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc" })]));
    api.deactivateUrl.mockReturnValue(new Promise((resolve) => (answer = resolve)));
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("abc");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));
    // While the request is on its way neither button can be pressed.
    expect(screen.getByRole("button", { name: "Deactivating…" }).hasAttribute("disabled")).toBe(
      true,
    );
    expect(screen.getByRole("button", { name: "Cancel" }).hasAttribute("disabled")).toBe(true);
    await act(async () => answer({ ok: true, data: undefined }));

    expect(rowCells("sho.rt/abc")[4]).toBe("Deactivated");
    expect(deactivateButton("abc")).toBeNull();
    expect(screen.queryByText(/This cannot be undone/)).toBeNull();
    expect(api.listUrls).toHaveBeenCalledTimes(1);
  });

  test("keeps the row deactivated after moving to another page and back", async () => {
    // The list answers with the state it had when the page first loaded.
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc" })], 0, 40));
    api.deactivateUrl.mockResolvedValue({ ok: true, data: undefined });
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("abc");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));
    await userEvent.click(screen.getByRole("link", { name: "Next" }));
    await userEvent.click(await screen.findByRole("link", { name: "Previous" }));

    await screen.findByRole("table");
    expect(rowCells("sho.rt/abc")[4]).toBe("Deactivated");
  });

  test("says the outcome is unknown after a network failure, lets the user press Confirm again, then drops the message", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc", customAlias: "my-trip" })]));
    api.deactivateUrl.mockResolvedValueOnce({ ok: false, error: { kind: "network" } });
    api.deactivateUrl.mockResolvedValueOnce({ ok: true, data: undefined });
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("my-trip");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));

    // The toast is not next to the row, so it names the link the way the row does.
    expect((await screen.findByRole("alert")).textContent).toBe(
      "Couldn't tell whether my-trip was deactivated. Trying again is safe.",
    );
    expect(rowCells("sho.rt/my-trip")[4]).toBe("Active");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));

    expect(rowCells("sho.rt/my-trip")[4]).toBe("Deactivated");
    expect(api.deactivateUrl).toHaveBeenCalledTimes(2);
    expect(screen.queryByRole("alert")).toBeNull();
  });

  test("gives the request ID of an unexpected error", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc" })]));
    api.deactivateUrl.mockResolvedValue({
      ok: false,
      error: {
        kind: "http",
        status: 500,
        type: "about:blank",
        title: "Internal Server Error",
        detail: null,
        requestId: "rid-9",
        retryAfterSeconds: null,
        fieldErrors: [],
      },
    });
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("abc");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));

    expect((await screen.findByRole("alert")).textContent).toBe(
      "Couldn't deactivate abc. Something went wrong on our side. If it keeps happening, please report request ID rid-9.",
    );
    // The question stays: Confirm can be pressed again.
    expect(screen.getByRole("button", { name: "Confirm" }).hasAttribute("disabled")).toBe(false);
    expect(rowCells("sho.rt/abc")[4]).toBe("Active");
  });

  test("on a 429 names the link and how long to wait, and keeps the question open", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc" })]));
    api.deactivateUrl.mockResolvedValue(TOO_MANY_REQUESTS);
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("abc");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));

    expect((await screen.findByRole("alert")).textContent).toBe(
      "Couldn't deactivate abc. Too many requests from your account. Please try again in 1 s.",
    );
    expect(screen.getByRole("button", { name: "Confirm" }).hasAttribute("disabled")).toBe(false);
  });

  test("closes the question when the login has ended: the guard moves to the login page", async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: "abc" })]));
    api.deactivateUrl.mockResolvedValue({ ok: false, error: { kind: "loggedOut" } });
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("abc");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));

    expect(screen.queryByText(/This cannot be undone/)).toBeNull();
    expect(screen.queryByRole("alert")).toBeNull();
    expect(rowCells("sho.rt/abc")[4]).toBe("Active");
  });

  test("asks on one row at a time", async () => {
    api.listUrls.mockResolvedValue(
      pageOf([link({ shortCode: "one" }), link({ shortCode: "two" })]),
    );
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("one");
    await askToDeactivate("two");

    expect(screen.getAllByText(/This cannot be undone/)).toHaveLength(1);
    expect(screen.getByText(/^Deactivate two\?/)).toBeTruthy();
    expect(deactivateButton("one")).toBeTruthy();
  });

  test("marks a link deactivated when its answer arrives after the question moved to another row", async () => {
    let answer: (result: ApiResult<void>) => void = () => {};
    api.listUrls.mockResolvedValue(
      pageOf([link({ shortCode: "one" }), link({ shortCode: "two" })]),
    );
    api.deactivateUrl.mockReturnValue(new Promise((resolve) => (answer = resolve)));
    renderAt("/links");
    await screen.findByRole("table");

    await askToDeactivate("one");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));
    await askToDeactivate("two");
    await act(async () => answer({ ok: true, data: undefined }));

    expect(rowCells("sho.rt/one")[4]).toBe("Deactivated");
    // The question on the other row is left as it was.
    expect(screen.getByText(/^Deactivate two\?/)).toBeTruthy();
  });
});
