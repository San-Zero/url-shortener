import type { SortDirection } from "./api";

// What /links shows, read from its query string (?page=2&direction=asc). The URL keeps it across
// Back, a reload and a bookmark. page here is zero-based like the API; the URL counts from 1.
export type ListParams = { page: number; direction: SortDirection };

// Anyone can edit the URL. An out-of-range value sent on would be a 400 (page < 0, or past the
// backend's int), so anything this does not recognise falls back to the default instead.
// Nine digits stay below 2^31 - 1, the backend's int limit.
const PAGE_PATTERN = /^[1-9]\d{0,8}$/;

export function readListParams(search: URLSearchParams): ListParams {
  const page = search.get("page");
  const direction = search.get("direction")?.toLowerCase();
  return {
    page: page !== null && PAGE_PATTERN.test(page) ? Number(page) - 1 : 0,
    direction: direction === "asc" ? "asc" : "desc",
  };
}

// The query string for a link to these params; defaults are left out, so page 1 is plain /links.
export function listSearch({ page, direction }: ListParams): string {
  const search = new URLSearchParams();
  if (page > 0) {
    search.set("page", String(page + 1));
  }
  if (direction !== "desc") {
    search.set("direction", direction);
  }
  const query = search.toString();
  return query === "" ? "" : `?${query}`;
}
