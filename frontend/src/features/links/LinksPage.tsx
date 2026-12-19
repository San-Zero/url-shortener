import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import type { ApiResult } from '../../api/client'
import { ExternalLink } from '../shared/ExternalLink'
import { formatDateTime } from '../shared/formatDateTime'
import { NETWORK_MESSAGE, unexpectedErrorMessage } from '../shared/formFailure'
import { ShortLink } from '../shared/ShortLink'
import { dismissToast, showToast } from '../shared/toasts'
import { deactivateUrl, listUrls, type UrlPage, type UrlSummary } from './api'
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
  // Short codes deactivated from this page. Kept across pages and reloads of the list: a
  // deactivation cannot be undone, so this can never go out of date.
  const [deactivated, setDeactivated] = useState<ReadonlySet<string>>(new Set())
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
        <LinkList
          data={result.data}
          params={params}
          deactivated={deactivated}
          onDeactivated={(code) => setDeactivated((codes) => new Set(codes).add(code))}
        />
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

// The one row asking "are you sure?", and whether its request is on its way. One row at a time:
// asking on another row moves the question there.
type Confirm = { code: string; sending: boolean }

function LinkList({
  data,
  params,
  deactivated,
  onDeactivated,
}: {
  data: UrlPage
  params: ListParams
  deactivated: ReadonlySet<string>
  onDeactivated: (code: string) => void
}) {
  const [confirm, setConfirm] = useState<Confirm | null>(null)

  // name is what the row shows (the alias, if any): a toast is not next to the row.
  async function deactivate(code: string, name: string) {
    setConfirm({ code, sending: true })
    const result = await deactivateUrl(code)
    const toastKey = `deactivate:${code}`
    if (result.ok) {
      // A 204 says what the link is now; asking for the list again would tell nothing new.
      onDeactivated(code)
      dismissToast(toastKey)
    } else if (result.error.kind !== 'loggedOut') {
      // DELETE is idempotent (a repeat is a 204 again), so the same button can simply be pressed again.
      showToast(
        toastKey,
        result.error.kind === 'network'
          ? `Couldn't tell whether ${name} was deactivated. Trying again is safe.`
          : `Couldn't deactivate ${name}. ${unexpectedErrorMessage(result.error.requestId)}`,
      )
    }
    // The user may have moved the question to another row meanwhile: leave that one alone.
    setConfirm((current) => {
      if (current?.code !== code) {
        return current
      }
      // After a failure the question stays, so Confirm can be pressed again.
      return result.ok || result.error.kind === 'loggedOut' ? null : { code, sending: false }
    })
  }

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
            <LinkRow
              key={url.shortCode}
              url={deactivated.has(url.shortCode) ? { ...url, active: false } : url}
              confirm={confirm?.code === url.shortCode ? confirm : null}
              onAsk={() => setConfirm({ code: url.shortCode, sending: false })}
              onCancel={() => setConfirm(null)}
              onConfirm={() => void deactivate(url.shortCode, url.customAlias ?? url.shortCode)}
            />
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

function LinkRow({
  url,
  confirm,
  onAsk,
  onCancel,
  onConfirm,
}: {
  url: UrlSummary
  confirm: Confirm | null
  onAsk: () => void
  onCancel: () => void
  onConfirm: () => void
}) {
  const name = url.customAlias ?? url.shortCode
  return (
    <tr>
      {/* The alias is the name the user chose; the short code works too and never changes. */}
      <td>
        <ShortLink code={name} />
      </td>
      <td>
        <ExternalLink url={url.originalUrl} />
      </td>
      <td>{formatDateTime(url.createdAt)}</td>
      <td>{url.expiresAt === null ? 'Never' : formatDateTime(url.expiresAt)}</td>
      <td>{status(url)}</td>
      <td>
        <Link to={`/links/${encodeURIComponent(url.shortCode)}/stats`}>Stats</Link>
        {/* Expired links can be deactivated too: the status then says Deactivated, as the redirect does. */}
        {url.active &&
          (confirm === null ? (
            <>
              {' '}
              <button type="button" onClick={onAsk} aria-label={`Deactivate ${name}`}>
                Deactivate
              </button>
            </>
          ) : (
            <div className="confirm">
              <p>Deactivate {name}? This cannot be undone: the link stops working and its code is never reused.</p>
              <button type="button" onClick={onConfirm} disabled={confirm.sending}>
                {confirm.sending ? 'Deactivating…' : 'Confirm'}
              </button>{' '}
              {/* Focus starts here, so Enter right after the first click does not deactivate. */}
              <button type="button" onClick={onCancel} disabled={confirm.sending} autoFocus>
                Cancel
              </button>
            </div>
          ))}
      </td>
    </tr>
  )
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
