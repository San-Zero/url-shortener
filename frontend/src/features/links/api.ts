import { apiFetch, type ApiResult } from '../../api/client'

// GET /api/urls (B-04). The keys are the backend's JSON contract.
export type UrlSummary = {
  shortCode: string
  originalUrl: string
  customAlias: string | null
  createdAt: string
  expiresAt: string | null
  active: boolean
}

export type UrlPage = {
  items: UrlSummary[]
  page: number
  size: number
  total: number
  totalPages: number
}

export type SortDirection = 'asc' | 'desc'

export const PAGE_SIZE = 20

// page is zero-based, as the API counts. Sorting is always by creation: the only field it offers.
export function listUrls(page: number, direction: SortDirection): Promise<ApiResult<UrlPage>> {
  const query = new URLSearchParams({
    page: String(page),
    size: String(PAGE_SIZE),
    sort: 'created',
    direction,
  })
  return apiFetch<UrlPage>(`/api/urls?${query}`)
}
