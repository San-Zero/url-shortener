import { expect, test } from "vitest";
import { listSearch, readListParams } from "./listParams";

function read(query: string) {
  return readListParams(new URLSearchParams(query));
}

test("counts pages from 1 in the URL and from 0 for the API", () => {
  expect(read("page=3&direction=asc")).toEqual({ page: 2, direction: "asc" });
});

test("defaults to the first page, newest first", () => {
  expect(read("")).toEqual({ page: 0, direction: "desc" });
});

test("accepts the direction in any case, as the backend does", () => {
  expect(read("direction=ASC").direction).toBe("asc");
});

// Each of these would otherwise be sent on and answered with a 400.
test.each(["page=0", "page=-1", "page=abc", "page=1.5", "page=01", "page=1000000000", "page="])(
  "falls back to the first page for %s",
  (query) => {
    expect(read(query).page).toBe(0);
  },
);

test("keeps the largest page that still fits the backend’s int", () => {
  expect(read("page=999999999").page).toBe(999999998);
});

test("falls back to newest first for an unknown direction", () => {
  expect(read("direction=sideways").direction).toBe("desc");
});

test("leaves defaults out of links, so page 1 is plain /links", () => {
  expect(listSearch({ page: 0, direction: "desc" })).toBe("");
  expect(listSearch({ page: 1, direction: "asc" })).toBe("?page=2&direction=asc");
});

test("reads back what it writes", () => {
  const params = { page: 4, direction: "asc" } as const;
  expect(read(listSearch(params).slice(1))).toEqual(params);
});
