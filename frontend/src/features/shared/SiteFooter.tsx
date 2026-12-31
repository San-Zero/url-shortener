import { Link } from "react-router";

// Where to report: abuse of a short link, and security issues in the site itself. The same
// addresses are in /.well-known/security.txt (docker/nginx/static) and the README: change them
// together. Both are Cloudflare Email Routing rules on sanzero.me; the catch-all is off, so an
// address without its own rule bounces.
export const ABUSE_EMAIL = "abuse@sanzero.me";
const SECURITY_EMAIL = "security@sanzero.me";

export function SiteFooter() {
  return (
    <footer className="border-t">
      <p className="mx-auto max-w-6xl px-4 py-6 text-sm text-muted-foreground">
        Short link used for phishing or malware? Send it to{" "}
        <a href={`mailto:${ABUSE_EMAIL}`}>{ABUSE_EMAIL}</a>. Security issues in this site:{" "}
        <a href={`mailto:${SECURITY_EMAIL}`}>{SECURITY_EMAIL}</a>.{" "}
        <Link to="/privacy">Privacy</Link>
      </p>
    </footer>
  );
}
