import { IconChartBar, IconLinkOff } from "@tabler/icons-react";
import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router";
import type { ApiResult } from "../../api/client";
import { Badge } from "@/components/ui/badge";
import { Button, buttonVariants } from "@/components/ui/button";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { ErrorAlert } from "../shared/ErrorAlert";
import { ExternalLink } from "../shared/ExternalLink";
import { formatDateTimeLines } from "../shared/formatDateTime";
import { NETWORK_MESSAGE, unexpectedErrorMessage } from "../shared/formFailure";
import { ShortLink } from "../shared/ShortLink";
import { dismissToast, showToast } from "../shared/toasts";
import { deactivateUrl, listUrls, type UrlPage, type UrlSummary } from "./api";
import { listSearch, readListParams, type ListParams } from "./listParams";

// The answer and the request it belongs to: a result for another page or order (an earlier,
// slower request) is never shown.
type Loaded = { key: string; result: ApiResult<UrlPage> };

export function LinksPage() {
  const [searchParams] = useSearchParams();
  const params = readListParams(searchParams);
  const { page, direction } = params;
  const [reloads, setReloads] = useState(0);
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  // Short codes deactivated from this page. Kept across pages and reloads of the list: a
  // deactivation cannot be undone, so this can never go out of date.
  const [deactivated, setDeactivated] = useState<ReadonlySet<string>>(new Set());
  const key = `${page}:${direction}:${reloads}`;

  useEffect(() => {
    let current = true;
    void listUrls(page, direction).then((result) => {
      // Moving to another page before this answer arrived makes it stale.
      if (current) {
        setLoaded({ key, result });
      }
    });
    return () => {
      current = false;
    };
  }, [key, page, direction]);

  const result = loaded?.key === key ? loaded.result : null;
  const otherDirection = direction === "desc" ? "asc" : "desc";

  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1>My links</h1>
        {/* A new order starts again from the first page. */}
        <Link
          to={`/links${listSearch({ page: 0, direction: otherDirection })}`}
          className={buttonVariants({ variant: "outline", size: "sm", className: "no-underline" })}
        >
          {otherDirection === "asc" ? "Show oldest first" : "Show newest first"}
        </Link>
      </div>
      {result === null ? (
        <p className="text-muted-foreground">Loading your links…</p>
      ) : result.ok ? (
        <LinkList
          data={result.data}
          params={params}
          deactivated={deactivated}
          onDeactivated={(code) => setDeactivated((codes) => new Set(codes).add(code))}
        />
      ) : result.error.kind === "loggedOut" ? null : (
        <>
          <ErrorAlert>
            {result.error.kind === "network"
              ? NETWORK_MESSAGE
              : unexpectedErrorMessage(result.error.requestId)}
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

// The one row asking "are you sure?", and whether its request is on its way. One row at a time:
// asking on another row moves the question there.
type Confirm = { code: string; sending: boolean };

function LinkList({
  data,
  params,
  deactivated,
  onDeactivated,
}: {
  data: UrlPage;
  params: ListParams;
  deactivated: ReadonlySet<string>;
  onDeactivated: (code: string) => void;
}) {
  const [confirm, setConfirm] = useState<Confirm | null>(null);

  // name is what the row shows (the alias, if any): a toast is not next to the row.
  async function deactivate(code: string, name: string) {
    setConfirm({ code, sending: true });
    const result = await deactivateUrl(code);
    const toastKey = `deactivate:${code}`;
    if (result.ok) {
      // A 204 says what the link is now; asking for the list again would tell nothing new.
      onDeactivated(code);
      dismissToast(toastKey);
    } else if (result.error.kind !== "loggedOut") {
      // DELETE is idempotent (a repeat is a 204 again), so the same button can simply be pressed again.
      showToast(
        toastKey,
        result.error.kind === "network"
          ? `Couldn't tell whether ${name} was deactivated. Trying again is safe.`
          : `Couldn't deactivate ${name}. ${unexpectedErrorMessage(result.error.requestId)}`,
      );
    }
    // The user may have moved the question to another row meanwhile: leave that one alone.
    setConfirm((current) => {
      if (current?.code !== code) {
        return current;
      }
      // After a failure the question stays, so Confirm can be pressed again.
      return result.ok || result.error.kind === "loggedOut" ? null : { code, sending: false };
    });
  }

  if (data.total === 0) {
    return (
      <p className="text-muted-foreground">
        You have no links yet. <Link to="/">Create a short link</Link>
      </p>
    );
  }
  // A page past the last one is a 200 with no items: an old bookmark, or links deactivated since.
  if (data.items.length === 0) {
    return (
      <p className="text-muted-foreground">
        No links on this page.{" "}
        <Link to={`/links${listSearch({ ...params, page: 0 })}`}>Go to the first page</Link>
      </p>
    );
  }
  return (
    <>
      <div className="rounded-lg border">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>Short link</TableHead>
              <TableHead>Destination</TableHead>
              <TableHead>Created</TableHead>
              <TableHead>Expires</TableHead>
              <TableHead>Status</TableHead>
              <TableHead>
                <span className="sr-only">Actions</span>
              </TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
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
          </TableBody>
        </Table>
      </div>
      <nav aria-label="Pages" className="flex items-center justify-end gap-2 text-sm">
        {params.page > 0 && (
          <Link
            to={`/links${listSearch({ ...params, page: params.page - 1 })}`}
            className={PAGER_LINK}
          >
            Previous
          </Link>
        )}
        <span className="text-muted-foreground">
          Page {params.page + 1} of {data.totalPages}
        </span>
        {params.page + 1 < data.totalPages && (
          <Link
            to={`/links${listSearch({ ...params, page: params.page + 1 })}`}
            className={PAGER_LINK}
          >
            Next
          </Link>
        )}
      </nav>
    </>
  );
}

function LinkRow({
  url,
  confirm,
  onAsk,
  onCancel,
  onConfirm,
}: {
  url: UrlSummary;
  confirm: Confirm | null;
  onAsk: () => void;
  onCancel: () => void;
  onConfirm: () => void;
}) {
  const name = url.customAlias ?? url.shortCode;
  return (
    <TableRow>
      {/* The alias is the name the user chose; the short code works too and never changes. */}
      <TableCell>
        <ShortLink code={name} />
      </TableCell>
      {/* One line, cut with an ellipsis; the full URL shows on hover and the link opens it whole. */}
      <TableCell className="max-w-xs">
        <div className="truncate" title={url.originalUrl}>
          <ExternalLink url={url.originalUrl} />
        </div>
      </TableCell>
      <TableCell>
        <DateTime iso={url.createdAt} />
      </TableCell>
      <TableCell>{url.expiresAt === null ? "Never" : <DateTime iso={url.expiresAt} />}</TableCell>
      <TableCell>
        <StatusBadge status={status(url)} />
      </TableCell>
      <TableCell>
        {/* nowrap: the two icons stay side by side however narrow the column gets. */}
        <div className="flex items-center gap-1">
          {/* Named per row, like Copy and Deactivate: a screen reader lists every row's links. */}
          <Link
            to={`/links/${encodeURIComponent(url.shortCode)}/stats`}
            className={buttonVariants({
              variant: "ghost",
              size: "icon-xs",
              className: "text-muted-foreground",
            })}
            aria-label={`Stats for ${name}`}
            title="Stats"
          >
            <IconChartBar aria-hidden="true" />
          </Link>
          {/* Expired links can be deactivated too: the status then says Deactivated, as the redirect does. */}
          {url.active &&
            (confirm === null ? (
              <Button
                type="button"
                variant="ghost"
                size="icon-xs"
                className="text-muted-foreground hover:text-destructive"
                onClick={onAsk}
                aria-label={`Deactivate ${name}`}
                title="Deactivate"
              >
                {/* A broken link, not a bin: the row and its clicks stay, only the redirect stops. */}
                <IconLinkOff aria-hidden="true" />
              </Button>
            ) : (
              <div className="grid max-w-56 gap-2 whitespace-normal">
                <p>
                  Deactivate {name}? This cannot be undone: the link stops working and its code is
                  never reused.
                </p>
                <div className="flex gap-2">
                  <Button
                    type="button"
                    variant="destructive"
                    size="xs"
                    onClick={onConfirm}
                    disabled={confirm.sending}
                  >
                    {confirm.sending ? "Deactivating…" : "Confirm"}
                  </Button>
                  {/* Focus starts here, so Enter right after the first click does not deactivate. */}
                  <Button
                    type="button"
                    variant="outline"
                    size="xs"
                    onClick={onCancel}
                    disabled={confirm.sending}
                    autoFocus
                  >
                    Cancel
                  </Button>
                </div>
              </div>
            ))}
        </div>
      </TableCell>
    </TableRow>
  );
}

// The date on one line and the time, with its offset, under it.
function DateTime({ iso }: { iso: string }) {
  const [date, time] = formatDateTimeLines(iso);
  return (
    <>
      <span className="block">{date}</span>
      <span className="block text-xs text-muted-foreground">{time}</span>
    </>
  );
}

const PAGER_LINK = buttonVariants({ variant: "outline", size: "sm", className: "no-underline" });

type Status = "Active" | "Expired" | "Deactivated";

const STATUS_VARIANT = {
  Active: "secondary",
  Expired: "outline",
  Deactivated: "destructive",
} as const;

function StatusBadge({ status }: { status: Status }) {
  return <Badge variant={STATUS_VARIANT[status]}>{status}</Badge>;
}

// In the order the redirect checks them: a deactivated link says so even after it has expired.
function status(url: UrlSummary): Status {
  if (!url.active) {
    return "Deactivated";
  }
  if (url.expiresAt !== null && Date.parse(url.expiresAt) <= Date.now()) {
    return "Expired";
  }
  return "Active";
}
