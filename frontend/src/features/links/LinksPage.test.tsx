// @vitest-environment jsdom
import { act, cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes, useNavigate } from 'react-router'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import type { ApiResult } from '../../api/client'
import type { SortDirection, UrlPage, UrlSummary } from './api'
import { LinksPage } from './LinksPage'

const api = vi.hoisted(() => ({
  listUrls: vi.fn<(page: number, direction: SortDirection) => Promise<ApiResult<UrlPage>>>(),
}))

vi.mock('../../api/client', () => ({ shortLinkUrl: (code: string) => `https://sho.rt/${code}` }))
vi.mock('./api', () => ({ listUrls: api.listUrls }))

function link(overrides: Partial<UrlSummary>): UrlSummary {
  return {
    shortCode: 'abc',
    originalUrl: 'https://example.com/a',
    customAlias: null,
    createdAt: '2026-12-01T00:00:00Z',
    expiresAt: null,
    active: true,
    ...overrides,
  }
}

function pageOf(items: UrlSummary[], page = 0, total = items.length): ApiResult<UrlPage> {
  return { ok: true, data: { items, page, size: 20, total, totalPages: Math.ceil(total / 20) } }
}

function BackButton() {
  const navigate = useNavigate()
  return (
    <button type="button" onClick={() => navigate(-1)}>
      Back
    </button>
  )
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
    </MemoryRouter>,
  )
}

function rowCells(name: string): string[] {
  const row = screen.getByRole('link', { name }).closest('tr')
  return within(row!)
    .getAllByRole('cell')
    .map((cell) => cell.textContent ?? '')
}

beforeEach(() => {
  api.listUrls.mockReset()
})

afterEach(cleanup)

describe('the query string', () => {
  test('asks for the first page, newest first, by default', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})]))
    renderAt('/links')

    await screen.findByRole('table')
    expect(api.listUrls).toHaveBeenCalledWith(0, 'desc')
  })

  test('asks for the page and order the URL names', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 2, 60))
    renderAt('/links?page=3&direction=asc')

    await screen.findByRole('table')
    expect(api.listUrls).toHaveBeenCalledWith(2, 'asc')
  })

  test('falls back to the defaults for values the API would refuse', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})]))
    renderAt('/links?page=-1&direction=sideways')

    await screen.findByRole('table')
    expect(api.listUrls).toHaveBeenCalledWith(0, 'desc')
  })

  test('returns to the same page with Back after opening a link’s stats', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 2, 60))
    renderAt('/links?page=3')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('link', { name: 'Stats' }))
    await user.click(screen.getByRole('button', { name: 'Back' }))

    await screen.findByRole('table')
    expect(api.listUrls).toHaveBeenLastCalledWith(2, 'desc')
  })
})

describe('the list', () => {
  test('shows each link with its status, in the order the redirect checks them', async () => {
    api.listUrls.mockResolvedValue(
      pageOf([
        link({ shortCode: 'live' }),
        link({ shortCode: 'old', expiresAt: '2000-01-01T00:00:00Z' }),
        link({ shortCode: 'off', active: false, expiresAt: '2000-01-01T00:00:00Z' }),
      ]),
    )
    renderAt('/links')

    await screen.findByRole('table')
    expect(rowCells('sho.rt/live')[4]).toBe('Active')
    expect(rowCells('sho.rt/old')[4]).toBe('Expired')
    expect(rowCells('sho.rt/off')[4]).toBe('Deactivated')
  })

  test('shows the alias as the short link when there is one, and Never for no expiry', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: 'abc', customAlias: 'my-alias' })]))
    renderAt('/links')

    await screen.findByRole('table')
    // The text leaves out the scheme; the link does not.
    expect(screen.getByRole('link', { name: 'sho.rt/my-alias' }).getAttribute('href')).toBe('https://sho.rt/my-alias')
    const cells = rowCells('sho.rt/my-alias')
    expect(cells[3]).toBe('Never')
    // Stats always go by the short code: it never changes.
    expect(screen.getByRole('link', { name: 'Stats' }).getAttribute('href')).toBe('/links/abc/stats')
  })

  test('copies each row’s own full short URL', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({ shortCode: 'abc' }), link({ shortCode: 'def', customAlias: 'trip' })]))
    renderAt('/links')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Copy sho.rt/trip' }))

    expect(await navigator.clipboard.readText()).toBe('https://sho.rt/trip')
  })

  test('links to the next page, and to no previous one from the first', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 0, 45))
    renderAt('/links?direction=asc')

    await screen.findByText('Page 1 of 3')
    expect(screen.getByRole('link', { name: 'Next' }).getAttribute('href')).toBe('/links?page=2&direction=asc')
    expect(screen.queryByRole('link', { name: 'Previous' })).toBeNull()
  })

  test('links to the previous page, and to no next one from the last', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 2, 45))
    renderAt('/links?page=3')

    await screen.findByText('Page 3 of 3')
    expect(screen.getByRole('link', { name: 'Previous' }).getAttribute('href')).toBe('/links?page=2')
    expect(screen.queryByRole('link', { name: 'Next' })).toBeNull()
  })

  test('starts again from the first page when the order changes', async () => {
    api.listUrls.mockResolvedValue(pageOf([link({})], 2, 60))
    renderAt('/links?page=3')

    expect((await screen.findByRole('link', { name: 'Show oldest first' })).getAttribute('href')).toBe(
      '/links?direction=asc',
    )
  })

  test('says there are no links yet, and links to the create page', async () => {
    api.listUrls.mockResolvedValue(pageOf([]))
    renderAt('/links')

    expect(await screen.findByText('You have no links yet.', { exact: false })).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Create a short link' }).getAttribute('href')).toBe('/')
  })

  test('offers the first page when the URL points past the last one', async () => {
    api.listUrls.mockResolvedValue(pageOf([], 9, 3))
    renderAt('/links?page=10')

    expect(await screen.findByText('No links on this page.', { exact: false })).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Go to the first page' }).getAttribute('href')).toBe('/links')
  })
})

describe('failures', () => {
  test('says the server cannot be reached, and asks again on Try again', async () => {
    api.listUrls.mockResolvedValueOnce({ ok: false, error: { kind: 'network' } })
    api.listUrls.mockResolvedValueOnce(pageOf([link({})]))
    renderAt('/links')

    expect((await screen.findByRole('alert')).textContent).toBe("Can't reach the server. Please try again in a moment.")
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))

    await screen.findByRole('table')
    expect(api.listUrls).toHaveBeenCalledTimes(2)
  })

  test('shows Loading, not the previous order’s links, while the next order is on its way', async () => {
    api.listUrls.mockResolvedValueOnce(pageOf([link({ shortCode: 'first' })]))
    api.listUrls.mockReturnValueOnce(new Promise(() => {}))
    renderAt('/links')
    await screen.findByRole('link', { name: 'sho.rt/first' })

    await userEvent.click(screen.getByRole('link', { name: 'Show oldest first' }))

    expect(screen.getByText('Loading your links…')).toBeTruthy()
    expect(screen.queryByRole('link', { name: 'sho.rt/first' })).toBeNull()
  })

  test('never shows the answer to an earlier, slower request', async () => {
    let answerFirst: (result: ApiResult<UrlPage>) => void = () => {}
    api.listUrls.mockReturnValueOnce(new Promise((resolve) => (answerFirst = resolve)))
    api.listUrls.mockResolvedValueOnce(pageOf([link({ shortCode: 'second' })]))
    renderAt('/links')

    // The order link shows while the first request is still on its way.
    await userEvent.click(screen.getByRole('link', { name: 'Show oldest first' }))
    await screen.findByRole('link', { name: 'sho.rt/second' })
    await act(async () => answerFirst(pageOf([link({ shortCode: 'first' })])))

    expect(screen.getByRole('link', { name: 'sho.rt/second' })).toBeTruthy()
    expect(screen.queryByRole('link', { name: 'sho.rt/first' })).toBeNull()
  })
})
