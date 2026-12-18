import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { shortLinkUrl, type ApiResult } from '../../api/client'
import { ExternalLink } from '../shared/ExternalLink'
import { formatDateTime } from '../shared/formatDateTime'
import { NETWORK_MESSAGE, unexpectedErrorMessage } from '../shared/formFailure'
import { listUrls, type UrlPage, type UrlSummary } from './api'
import { listSearch, readListParams, type ListParams } from './listParams'

// The answer and the request it belongs to: a result for another page or order (an earlier,
// slower request) is never shown.
type Loaded = { key: string; result: ApiResult<UrlPage> }

export function LinksPage() {
  const [searchParams] = useSearchParams()
  const params = readListParams(searchParams)
  const { page, direction } = params
  const [reloads, setReloads] = useState(0)
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const key = `${page}:${direction}:${reloads}`

  useEffect(() => {
    let current = true
    void listUrls(page, direction).then((result) => {
      // Moving to another page before this answer arrived makes it stale.
      if (current) {
        setLoaded({ key, result })
      }
    })
    return () => {
      current = false
    }
  }, [key, page, direction])

  const result = loaded?.key === key ? loaded.result : null
  const otherDirection = direction === 'desc' ? 'asc' : 'desc'

  return (
    <>
      <h1>My links</h1>
      <p>
        {/* A new order starts again from the first page. */}
        <Link to={`/links${listSearch({ page: 0, direction: otherDirection })}`}>
          {otherDirection === 'asc' ? 'Show oldest first' : 'Show newest first'}
        </Link>
      </p>
      {result === null ? (
        <p>Loading your links…</p>
      ) : result.ok ? (
        <LinkList data={result.data} params={params} />
      ) : result.error.kind === 'loggedOut' ? null : (
        <>
          <p role="alert" className="form-error">
            {result.error.kind === 'network' ? NETWORK_MESSAGE : unexpectedErrorMessage(result.error.requestId)}
          </p>
          <button type="button" onClick={() => setReloads((count) => count + 1)}>
            Try again
          </button>
        </>
      )}
    </>
  )
}

function LinkList({ data, params }: { data: UrlPage; params: ListParams }) {
  if (data.total === 0) {
    return (
      <p>
        You have no links yet. <Link to="/">Create a short link</Link>
      </p>
    )
  }
  // A page past the last one is a 200 with no items: an old bookmark, or links deactivated since.
  if (data.items.length === 0) {
    return (
      <p>
        No links on this page. <Link to={`/links${listSearch({ ...params, page: 0 })}`}>Go to the first page</Link>
      </p>
    )
  }
  return (
    <>
      <table>
        <thead>
          <tr>
            <th>Short link</th>
            <th>Destination</th>
            <th>Created</th>
            <th>Expires</th>
            <th>Status</th>
            <th>
              <span className="visually-hidden">Actions</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {data.items.map((url) => (
            <LinkRow key={url.shortCode} url={url} />
          ))}
        </tbody>
      </table>
      <nav aria-label="Pages" className="pager">
        {params.page > 0 && <Link to={`/links${listSearch({ ...params, page: params.page - 1 })}`}>Previous</Link>}
        <span>
          Page {params.page + 1} of {data.totalPages}
        </span>
        {params.page + 1 < data.totalPages && (
          <Link to={`/links${listSearch({ ...params, page: params.page + 1 })}`}>Next</Link>
        )}
      </nav>
    </>
  )
}

function LinkRow({ url }: { url: UrlSummary }) {
  return (
    <tr>
      {/* The alias is the name the user chose; the short code works too and never changes. */}
      <td>
        <ShortLink code={url.customAlias ?? url.shortCode} />
      </td>
      <td>
        <ExternalLink url={url.originalUrl} />
      </td>
      <td>{formatDateTime(url.createdAt)}</td>
      <td>{url.expiresAt === null ? 'Never' : formatDateTime(url.expiresAt)}</td>
      <td>{status(url)}</td>
      <td>
        <Link to={`/links/${encodeURIComponent(url.shortCode)}/stats`}>Stats</Link>
      </td>
    </tr>
  )
}

// Shown without the scheme ("url.sanzero.me/dk"), as Bitly does; the link itself is the full URL.
function ShortLink({ code }: { code: string }) {
  const url = shortLinkUrl(code)
  return <ExternalLink url={url} label={url.replace(/^https?:\/\//, '')} />
}

// In the order the redirect checks them: a deactivated link says so even after it has expired.
function status(url: UrlSummary): string {
  if (!url.active) {
    return 'Deactivated'
  }
  if (url.expiresAt !== null && Date.parse(url.expiresAt) <= Date.now()) {
    return 'Expired'
  }
  return 'Active'
}
