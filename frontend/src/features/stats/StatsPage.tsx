import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import type { ApiResult } from '../../api/client'
import { formatDateTime } from '../shared/formatDateTime'
import { NETWORK_MESSAGE, unexpectedErrorMessage } from '../shared/formFailure'
import { ShortLink } from '../shared/ShortLink'
import { getUrlStats, type DayBucket, type UrlStats } from './api'
import { formatUtcDate } from './formatUtcDate'

// Not worth retrying: the same request gets the same answer.
const FINAL_FAILURES: Readonly<Partial<Record<string, string>>> = {
  '/problems/url-not-found': 'No link with this code.',
  // Whether a code exists is no secret (a redirect tells anyone), so the page can say why.
  '/problems/access-denied': 'This link belongs to another account.',
}

// The answer and the code it belongs to: an answer for the previous code is never shown.
type Loaded = { key: string; result: ApiResult<UrlStats> }

export function StatsPage() {
  const code = useParams().code ?? ''
  const [reloads, setReloads] = useState(0)
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const key = `${code}:${reloads}`

  useEffect(() => {
    let current = true
    void getUrlStats(code).then((result) => {
      if (current) {
        setLoaded({ key, result })
      }
    })
    return () => {
      current = false
    }
  }, [key, code])

  const result = loaded?.key === key ? loaded.result : null

  return (
    <>
      <h1>Stats for {code}</h1>
      {result === null ? (
        <p>Loading stats…</p>
      ) : result.ok ? (
        <Stats code={code} stats={result.data} />
      ) : result.error.kind === 'loggedOut' ? null : result.error.kind === 'http' &&
        FINAL_FAILURES[result.error.type] !== undefined ? (
        <p role="alert" className="form-error">
          {FINAL_FAILURES[result.error.type]}
        </p>
      ) : (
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

function Stats({ code, stats }: { code: string; stats: UrlStats }) {
  const { timezone, buckets } = stats.daily
  const most = Math.max(0, ...buckets.map((bucket) => bucket.clicks))
  return (
    <>
      <p>
        <ShortLink code={code} />
      </p>
      <p>All-time clicks: {stats.allTimeClicks}</p>
      <h2>Last 7 days ({timezone})</h2>
      <DayStartNote timezone={timezone} newest={buckets.at(-1)} />
      <table>
        <thead>
          <tr>
            <th>Day</th>
            <th>Clicks</th>
          </tr>
        </thead>
        <tbody>
          {buckets.map((bucket) => (
            <tr key={bucket.date}>
              <td>{formatUtcDate(bucket.date)}</td>
              <td>
                {/* A flex row inside the cell: display: flex on the td would stop it being a cell. */}
                <div className="clicks">
                  <span>{bucket.clicks}</span>
                  {/* The bar repeats the number, so screen readers skip it. Its width is a share of
                      the track, the same for every row, so the bars compare. */}
                  <span className="bar-track" aria-hidden="true">
                    <span className="bar" style={{ width: `${most === 0 ? 0 : (bucket.clicks / most) * 100}%` }} />
                  </span>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  )
}

// The days do not match the user's own: in Taiwan a click at 07:30 counts for the day before.
// The counts cannot be moved into the user's days (a UTC day spans two of them, and the totals no
// longer say when each click happened), so the page says when its newest day began, in the
// user's time. Shown only for UTC, the one zone whose midnight the page can compute.
function DayStartNote({ timezone, newest }: { timezone: string; newest: DayBucket | undefined }) {
  if (timezone !== 'UTC' || newest === undefined) {
    return null
  }
  return (
    <p>
      Days are counted in UTC, not in your time zone: {formatUtcDate(newest.date)} began at{' '}
      {formatDateTime(`${newest.date}T00:00:00Z`)} your time.
    </p>
  )
}
