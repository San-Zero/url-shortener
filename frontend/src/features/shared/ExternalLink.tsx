// A URL that came from the API, shown as a link only when it is http or https. React 19 blocks
// javascript: in href but lets data: through, and the backend's @SafeUrl does not cover rows
// written before it existed or straight into the database. Anything else is shown as text.
// label replaces only the text shown; the link always goes to the full url.
export function ExternalLink({ url, label = url }: { url: string; label?: string }) {
  if (!isWebUrl(url)) {
    return <span>{label}</span>;
  }
  // A new tab, without our window (noopener) or this page's address (noreferrer) for the target.
  return (
    <a href={url} target="_blank" rel="noopener noreferrer">
      {label}
    </a>
  );
}

function isWebUrl(url: string): boolean {
  try {
    const { protocol } = new URL(url);
    return protocol === "http:" || protocol === "https:";
  } catch {
    // Not an absolute URL at all.
    return false;
  }
}
