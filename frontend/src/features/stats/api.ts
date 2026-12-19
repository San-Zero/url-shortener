import { apiFetch, type ApiResult } from "../../api/client";

// GET /api/urls/{code}/stats (P3-03). The keys are the backend's JSON contract.
export type UrlStats = {
  allTimeClicks: number;
  daily: {
    // The zone the days are counted in. Always "UTC" for now (B-30 would let the client choose).
    timezone: string;
    // Seven days, oldest first, the last one today. A day without clicks is there with 0.
    buckets: DayBucket[];
  };
};

export type DayBucket = {
  // A calendar date in daily.timezone ("2026-12-19"), not an instant.
  date: string;
  clicks: number;
};

// code is the short code or the alias: the backend looks up both.
export function getUrlStats(code: string): Promise<ApiResult<UrlStats>> {
  return apiFetch<UrlStats>(`/api/urls/${encodeURIComponent(code)}/stats`);
}
