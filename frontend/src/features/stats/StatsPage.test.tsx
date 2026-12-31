// @vitest-environment jsdom
import { act, cleanup, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Link, MemoryRouter, Route, Routes } from "react-router";
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import type { ApiResult } from "../../api/client";
import type { UrlStats } from "./api";
import { StatsPage } from "./StatsPage";

const api = vi.hoisted(() => ({
  getUrlStats: vi.fn<(code: string) => Promise<ApiResult<UrlStats>>>(),
}));

vi.mock("../../api/client", () => ({ shortLinkUrl: (code: string) => `https://sho.rt/${code}` }));
vi.mock("./api", () => ({ getUrlStats: api.getUrlStats }));

const DATES = [
  "2026-12-13",
  "2026-12-14",
  "2026-12-15",
  "2026-12-16",
  "2026-12-17",
  "2026-12-18",
  "2026-12-19",
];

function statsOf(clicks: number[], allTimeClicks = 99, timezone = "UTC"): ApiResult<UrlStats> {
  return {
    ok: true,
    data: {
      allTimeClicks,
      daily: { timezone, buckets: DATES.map((date, i) => ({ date, clicks: clicks[i] })) },
    },
  };
}

function failure(
  status: number,
  type: string,
  requestId: string | null = null,
  retryAfterSeconds: number | null = null,
): ApiResult<UrlStats> {
  return {
    ok: false,
    error: {
      kind: "http",
      status,
      type,
      title: "Title",
      detail: null,
      requestId,
      fieldErrors: [],
      retryAfterSeconds,
    },
  };
}

function renderAt(path: string) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Link to="/links/other/stats">Other link</Link>
      <Routes>
        <Route path="/links/:code/stats" element={<StatsPage />} />
      </Routes>
    </MemoryRouter>,
  );
}

function rows(): string[][] {
  const [, ...body] = screen.getAllByRole("row");
  return body.map((row) =>
    within(row)
      .getAllByRole("cell")
      .map((cell) => cell.textContent ?? ""),
  );
}

function barWidths(): string[] {
  return Array.from(document.querySelectorAll<HTMLElement>(".bar")).map((bar) => bar.style.width);
}

// The texts below assume the en-US locale, which Node picks from LANG (en_US.UTF-8 here, C.UTF-8
// on CI). The time zone is set per test: Taipei by default, New York where the date would slip.
beforeEach(() => {
  api.getUrlStats.mockReset();
  vi.stubEnv("TZ", "Asia/Taipei");
});

afterEach(() => {
  cleanup();
  vi.unstubAllEnvs();
});

describe("the stats", () => {
  test("asks for the code in the URL, and shows its short link and all-time clicks", async () => {
    api.getUrlStats.mockResolvedValue(statsOf([0, 0, 0, 0, 0, 0, 3], 12));
    renderAt("/links/abc/stats");

    await screen.findByRole("table");
    expect(api.getUrlStats).toHaveBeenCalledWith("abc");
    expect(screen.getByRole("link", { name: "sho.rt/abc" }).getAttribute("href")).toBe(
      "https://sho.rt/abc",
    );
    expect(screen.getByText("All-time clicks: 12")).toBeTruthy();
  });

  test("shows one row per day, oldest first, with the clicks as text", async () => {
    api.getUrlStats.mockResolvedValue(statsOf([0, 1, 2, 3, 4, 5, 6]));
    renderAt("/links/abc/stats");

    await screen.findByRole("table");
    // Only the number is text: the bar has none.
    expect(rows().map(([, clicks]) => clicks)).toEqual(["0", "1", "2", "3", "4", "5", "6"]);
    expect(rows()[0][0]).toBe("Sun, Dec 13");
    expect(rows()[6][0]).toBe("Sat, Dec 19");
  });

  test("draws each bar as a share of the busiest day, hidden from screen readers", async () => {
    api.getUrlStats.mockResolvedValue(statsOf([0, 1, 2, 4, 0, 0, 0]));
    renderAt("/links/abc/stats");

    await screen.findByRole("table");
    expect(barWidths()).toEqual(["0%", "25%", "50%", "100%", "0%", "0%", "0%"]);
    for (const track of document.querySelectorAll(".bar-track")) {
      expect(track.getAttribute("aria-hidden")).toBe("true");
    }
  });

  test("draws no bars for a week without clicks", async () => {
    api.getUrlStats.mockResolvedValue(statsOf([0, 0, 0, 0, 0, 0, 0]));
    renderAt("/links/abc/stats");

    await screen.findByRole("table");
    expect(barWidths()).toEqual(["0%", "0%", "0%", "0%", "0%", "0%", "0%"]);
  });

  test("names the time zone of the days, and says when the newest one began in the user’s time", async () => {
    api.getUrlStats.mockResolvedValue(statsOf([0, 0, 0, 0, 0, 0, 0]));
    renderAt("/links/abc/stats");

    expect((await screen.findByRole("heading", { level: 2 })).textContent).toBe(
      "Last 7 days (UTC)",
    );
    expect(screen.getByText(/^Days are counted in UTC/).textContent).toBe(
      "Days are counted in UTC, not in your time zone: Sat, Dec 19 began at Dec 19, 2026, 8:00 AM GMT+8 your time.",
    );
  });

  test("west of UTC, says the newest day began the evening before, and keeps the row dates", async () => {
    vi.stubEnv("TZ", "America/New_York");
    api.getUrlStats.mockResolvedValue(statsOf([0, 0, 0, 0, 0, 0, 0]));
    renderAt("/links/abc/stats");

    await screen.findByRole("table");
    expect(screen.getByText(/^Days are counted in UTC/).textContent).toBe(
      "Days are counted in UTC, not in your time zone: Sat, Dec 19 began at Dec 18, 2026, 7:00 PM GMT-5 your time.",
    );
    expect(rows().map(([day]) => day)).toEqual([
      "Sun, Dec 13",
      "Mon, Dec 14",
      "Tue, Dec 15",
      "Wed, Dec 16",
      "Thu, Dec 17",
      "Fri, Dec 18",
      "Sat, Dec 19",
    ]);
  });

  test("leaves the note out for a zone other than UTC, whose midnight it cannot compute", async () => {
    api.getUrlStats.mockResolvedValue(statsOf([0, 0, 0, 0, 0, 0, 0], 0, "Asia/Taipei"));
    renderAt("/links/abc/stats");

    expect((await screen.findByRole("heading", { level: 2 })).textContent).toBe(
      "Last 7 days (Asia/Taipei)",
    );
    expect(screen.queryByText(/^Days are counted in/)).toBeNull();
  });
});

describe("failures", () => {
  test.each([
    ["/problems/url-not-found", 404, "No link with this code."],
    ["/problems/access-denied", 403, "This link belongs to another account."],
  ])("explains %s, and offers no retry", async (type, status, message) => {
    api.getUrlStats.mockResolvedValue(failure(status, type));
    renderAt("/links/abc/stats");

    expect((await screen.findByRole("alert")).textContent).toBe(message);
    expect(screen.queryByRole("button", { name: "Try again" })).toBeNull();
    // The short link is shown only for a link the user owns.
    expect(screen.queryByRole("link", { name: "sho.rt/abc" })).toBeNull();
  });

  test("says the server cannot be reached, and asks again on Try again", async () => {
    api.getUrlStats.mockResolvedValueOnce({ ok: false, error: { kind: "network" } });
    api.getUrlStats.mockResolvedValueOnce(statsOf([0, 0, 0, 0, 0, 0, 1]));
    renderAt("/links/abc/stats");

    expect((await screen.findByRole("alert")).textContent).toBe(
      "Can't reach the server. Please try again in a moment.",
    );
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));

    await screen.findByRole("table");
    expect(api.getUrlStats).toHaveBeenCalledTimes(2);
  });

  test("gives the request ID of an unexpected error, and offers a retry", async () => {
    api.getUrlStats.mockResolvedValue(failure(500, "about:blank", "rid-1"));
    renderAt("/links/abc/stats");

    expect((await screen.findByRole("alert")).textContent).toBe(
      "Something went wrong on our side. If it keeps happening, please report request ID rid-1.",
    );
    expect(screen.getByRole("button", { name: "Try again" })).toBeTruthy();
  });

  // Neither is a problem on our side: the first is this account's own limit, the second is
  // everyone's stats requests together.
  test.each([
    [
      failure(429, "about:blank", "rid-1", 6),
      "Too many requests from your account. Please try again in 6 s.",
    ],
    [
      failure(503, "/problems/stats-busy", "rid-1"),
      "Too many people are viewing stats right now. Please try again in a moment.",
    ],
  ])("says why a limit refused the request, and offers a retry (%#)", async (refusal, message) => {
    api.getUrlStats.mockResolvedValueOnce(refusal);
    api.getUrlStats.mockResolvedValueOnce(statsOf([0, 0, 0, 0, 0, 0, 1]));
    renderAt("/links/abc/stats");

    expect((await screen.findByRole("alert")).textContent).toBe(message);
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));

    await screen.findByRole("table");
  });

  test("shows nothing when the login has ended: the guard moves to the login page", async () => {
    api.getUrlStats.mockResolvedValue({ ok: false, error: { kind: "loggedOut" } });
    renderAt("/links/abc/stats");

    await act(async () => {});
    expect(screen.queryByRole("alert")).toBeNull();
    expect(screen.queryByText("Loading stats…")).toBeNull();
  });

  test("shows Loading, not the previous link’s numbers, while the next link’s stats are on their way", async () => {
    api.getUrlStats.mockResolvedValueOnce(statsOf([0, 0, 0, 0, 0, 0, 1], 1));
    api.getUrlStats.mockReturnValueOnce(new Promise(() => {}));
    renderAt("/links/abc/stats");
    await screen.findByText("All-time clicks: 1");

    await userEvent.click(screen.getByRole("link", { name: "Other link" }));

    expect(screen.getByRole("heading", { level: 1 }).textContent).toBe("Stats for other");
    expect(screen.getByText("Loading stats…")).toBeTruthy();
    expect(screen.queryByText("All-time clicks: 1")).toBeNull();
  });

  test("never shows the answer for the previous link", async () => {
    let answerFirst: (result: ApiResult<UrlStats>) => void = () => {};
    api.getUrlStats.mockReturnValueOnce(new Promise((resolve) => (answerFirst = resolve)));
    api.getUrlStats.mockResolvedValueOnce(statsOf([0, 0, 0, 0, 0, 0, 2], 2));
    renderAt("/links/abc/stats");

    await userEvent.click(screen.getByRole("link", { name: "Other link" }));
    await screen.findByText("All-time clicks: 2");
    await act(async () => answerFirst(statsOf([0, 0, 0, 0, 0, 0, 1], 1)));

    expect(screen.getByRole("heading", { level: 1 }).textContent).toBe("Stats for other");
    expect(screen.getByText("All-time clicks: 2")).toBeTruthy();
    expect(screen.queryByText("All-time clicks: 1")).toBeNull();
  });
});
