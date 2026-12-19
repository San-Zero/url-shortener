import { expect, test, vi } from "vitest";
import { getUrlStats } from "./api";

const apiFetch = vi.hoisted(() => vi.fn(async () => ({ ok: false, error: { kind: "network" } })));

vi.mock("../../api/client", () => ({ apiFetch }));

// The code comes from the page's URL, which anyone can type: it must stay one path segment.
test("puts the code into the path as one encoded segment", async () => {
  await getUrlStats("a/b c");

  expect(apiFetch).toHaveBeenCalledWith("/api/urls/a%2Fb%20c/stats");
});
