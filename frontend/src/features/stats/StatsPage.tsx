import { useEffect, useState } from "react";
import { useParams } from "react-router";
import type { ApiResult } from "../../api/client";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { ErrorAlert } from "../shared/ErrorAlert";
import { formatDateTime } from "../shared/formatDateTime";
import { httpErrorMessage, NETWORK_MESSAGE } from "../shared/formFailure";
import { ShortLink } from "../shared/ShortLink";
import { getUrlStats, type DayBucket, type UrlStats } from "./api";
import { formatUtcDate } from "./formatUtcDate";

// Not worth retrying: the same request gets the same answer.
const FINAL_FAILURES: Readonly<Partial<Record<string, string>>> = {
  "/problems/url-not-found": "No link with this code.",
  // Whether a code exists is no secret (a redirect tells anyone), so the page can say why.
  "/problems/access-denied": "This link belongs to another account.",
};

// The same request can succeed a moment later, so these keep the Try again button.
const RETRYABLE_FAILURES: Readonly<Partial<Record<string, string>>> = {
  // The site-wide limit on stats queries, not this account's: the server cannot say how long.
  "/problems/stats-busy":
    "Too many people are viewing stats right now. Please try again in a moment.",
};

// The answer and the code it belongs to: an answer for the previous code is never shown.
type Loaded = { key: string; result: ApiResult<UrlStats> };

export function StatsPage() {
  const code = useParams().code ?? "";
  const [reloads, setReloads] = useState(0);
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const key = `${code}:${reloads}`;

  useEffect(() => {
    let current = true;
    void getUrlStats(code).then((result) => {
      if (current) {
        setLoaded({ key, result });
      }
    });
    return () => {
      current = false;
    };
  }, [key, code]);

  const result = loaded?.key === key ? loaded.result : null;

  return (
    <div className="grid gap-4">
      <h1>Stats for {code}</h1>
      {result === null ? (
        <p className="text-muted-foreground">Loading stats…</p>
      ) : result.ok ? (
        <Stats code={code} stats={result.data} />
      ) : result.error.kind === "loggedOut" ? null : result.error.kind === "http" &&
        FINAL_FAILURES[result.error.type] !== undefined ? (
        <ErrorAlert>{FINAL_FAILURES[result.error.type]}</ErrorAlert>
      ) : (
        <>
          <ErrorAlert>
            {result.error.kind === "network"
              ? NETWORK_MESSAGE
              : (RETRYABLE_FAILURES[result.error.type] ?? httpErrorMessage(result.error))}
          </ErrorAlert>
          <Button
            type="button"
            variant="outline"
            className="w-fit"
            onClick={() => setReloads((count) => count + 1)}
          >
            Try again
          </Button>
        </>
      )}
    </div>
  );
}

function Stats({ code, stats }: { code: string; stats: UrlStats }) {
  const { timezone, buckets } = stats.daily;
  const most = Math.max(0, ...buckets.map((bucket) => bucket.clicks));
  return (
    <>
      <Card>
        <CardContent className="flex flex-wrap items-center justify-between gap-4">
          <ShortLink code={code} />
          <p className="text-lg font-semibold">All-time clicks: {stats.allTimeClicks}</p>
        </CardContent>
      </Card>
      <Card>
        <CardHeader>
          <h2>Last 7 days ({timezone})</h2>
          <DayStartNote timezone={timezone} newest={buckets.at(-1)} />
        </CardHeader>
        <CardContent>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead className="w-32">Day</TableHead>
                <TableHead>Clicks</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {buckets.map((bucket) => (
                <TableRow key={bucket.date}>
                  <TableCell>{formatUtcDate(bucket.date)}</TableCell>
                  <TableCell>
                    {/* A flex row inside the cell: display: flex on the td would stop it being a cell. */}
                    <div className="flex items-center gap-3">
                      <span className="w-10 text-right tabular-nums">{bucket.clicks}</span>
                      {/* The bar repeats the number, so screen readers skip it. Its width is a share of
                          the track, the same for every row, so the bars compare. bar and bar-track
                          are hooks for the tests. */}
                      <span className="bar-track h-3 max-w-80 flex-1" aria-hidden="true">
                        <span
                          className="bar block h-full rounded-sm bg-chart-2"
                          style={{ width: `${most === 0 ? 0 : (bucket.clicks / most) * 100}%` }}
                        />
                      </span>
                    </div>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </CardContent>
      </Card>
    </>
  );
}

// The days do not match the user's own: in Taiwan a click at 07:30 counts for the day before.
// The counts cannot be moved into the user's days (a UTC day spans two of them, and the totals no
// longer say when each click happened), so the page says when its newest day began, in the
// user's time. Shown only for UTC, the one zone whose midnight the page can compute.
function DayStartNote({ timezone, newest }: { timezone: string; newest: DayBucket | undefined }) {
  if (timezone !== "UTC" || newest === undefined) {
    return null;
  }
  return (
    <p className="text-sm text-muted-foreground">
      Days are counted in UTC, not in your time zone: {formatUtcDate(newest.date)} began at{" "}
      {formatDateTime(`${newest.date}T00:00:00Z`)} your time.
    </p>
  );
}
