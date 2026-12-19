import { apiFetch, type ApiResult } from "../../api/client";

// GET /api/urls (B-04). The keys are the backend's JSON contract.
export type UrlSummary = {
  shortCode: string;
  originalUrl: string;
  customAlias: string | null;
  createdAt: string;
  expiresAt: string | null;
  active: boolean;
};

export type UrlPage = {
  items: UrlSummary[];
  page: number;
  size: number;
  total: number;
  totalPages: number;
};

export type SortDirection = "asc" | "desc";

export const PAGE_SIZE = 20;

// page is zero-based, as the API counts. Sorting is always by creation: the only field it offers.
export function listUrls(page: number, direction: SortDirection): Promise<ApiResult<UrlPage>> {
  const query = new URLSearchParams({
    page: String(page),
    size: String(PAGE_SIZE),
    sort: "created",
    direction,
  });
  return apiFetch<UrlPage>(`/api/urls?${query}`);
}

// POST /api/urls. A field left undefined is left out of the JSON: no alias, never expires.
// Without a login the request carries no Authorization header, which the backend treats as
// anonymous (and refuses with 401 while anonymous links are switched off).
export type CreateUrlRequest = {
  originalUrl: string;
  customAlias?: string;
  expiresAt?: string;
};

export type CreatedUrl = {
  shortCode: string;
  originalUrl: string;
  customAlias: string | null;
  // What the backend stored: it shortens an anonymous link's lifetime to its own limit.
  expiresAt: string | null;
};

export function createUrl(request: CreateUrlRequest): Promise<ApiResult<CreatedUrl>> {
  return apiFetch<CreatedUrl>("/api/urls", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(request),
  });
}

// DELETE /api/urls/{code} (P4-04): a soft delete, owner only. Idempotent: deactivating a link
// that is already deactivated is a 204 again, so a request with an unknown outcome can be repeated.
export function deactivateUrl(shortCode: string): Promise<ApiResult<void>> {
  return apiFetch<void>(`/api/urls/${encodeURIComponent(shortCode)}`, { method: "DELETE" });
}
