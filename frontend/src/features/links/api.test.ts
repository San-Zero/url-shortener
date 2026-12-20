import { beforeEach, expect, test, vi } from "vitest";
import { deactivateUrl } from "./api";

const apiFetch = vi.hoisted(() => vi.fn(async () => ({ ok: true, data: undefined })));

vi.mock("../../api/client", () => ({ apiFetch }));

beforeEach(() => {
  apiFetch.mockClear();
});

test("deactivates with a DELETE on the link, its code encoded as one path segment", async () => {
  await deactivateUrl("a/b c");

  expect(apiFetch).toHaveBeenCalledWith("/api/urls/a%2Fb%20c", { method: "DELETE" });
});
