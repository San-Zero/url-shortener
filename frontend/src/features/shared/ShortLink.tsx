import { shortLinkUrl } from "../../api/client";
import { CopyButton } from "./CopyButton";
import { ExternalLink } from "./ExternalLink";

// A short link and its Copy button. Shown without the scheme ("url.sanzero.me/dk"), as Bitly
// does; the link and the copied text are always the full URL, which opens when pasted.
export function ShortLink({ code }: { code: string }) {
  const url = shortLinkUrl(code);
  const label = url.replace(/^https?:\/\//, "");
  return (
    <span className="inline-flex items-center gap-2 whitespace-nowrap">
      <ExternalLink url={url} label={label} />
      <CopyButton text={url} label={label} />
    </span>
  );
}
