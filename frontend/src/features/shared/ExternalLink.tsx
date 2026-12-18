// A URL that came from the API, shown as a link only when it is http or https. React 19 blocks
// javascript: in href but lets data: through, and the backend's @SafeUrl does not cover rows
// written before it existed or straight into the database. Anything else is shown as text.
export function ExternalLink({ url }: { url: string }) {
  if (!isWebUrl(url)) {
    return <span>{url}</span>
  }
  // A new tab, without our window (noopener) or this page's address (noreferrer) for the target.
  return (
    <a href={url} target="_blank" rel="noopener noreferrer">
      {url}
    </a>
  )
}

function isWebUrl(url: string): boolean {
  try {
    const { protocol } = new URL(url)
    return protocol === 'http:' || protocol === 'https:'
  } catch {
    // Not an absolute URL at all.
    return false
  }
}
