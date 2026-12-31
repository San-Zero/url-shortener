import type { ReactNode } from "react";
import { ABUSE_EMAIL } from "../shared/SiteFooter";

// Every statement here describes something the system does today: change this page together with
// the tables, the log retention (ops/journald), the backups or the link check (ops/backup).
// The deletion section follows "Delete an account" in docs/deploy.md.
export function PrivacyPage() {
  return (
    <article className="mx-auto grid w-full max-w-2xl gap-8">
      <header className="grid gap-2">
        <h1>Privacy</h1>
        <p className="text-muted-foreground">
          What this site stores, for how long, and how to have it deleted. There are no ads and no
          tracking scripts.
        </p>
      </header>

      <Section title="Your account">
        <li>Your email address, to log you in. It is not verified and we send no newsletters.</li>
        <li>A hash of your password (BCrypt), never the password itself.</li>
        <li>When the account was created.</li>
        <li>
          A hash of each login token. It is deleted about two weeks after you last used that login.
        </li>
        <li>The account is kept until you ask us to delete it.</li>
      </Section>

      <Section title="Your links">
        <li>
          The destination, the short code, your custom alias, and when the link was created and
          expires.
        </li>
        <li>
          Short links are public. Anyone who has one can open it, and short codes can be guessed, so
          don't link to anything that must stay secret.
        </li>
        <li>
          An expired or deactivated link stops working, but its record is kept. This includes links
          created without an account. There is no fixed deletion date.
        </li>
      </Section>

      <Section title="When someone opens a short link">
        <li>
          We store the time, the browser's User-Agent and a shortened IP address: 203.0.113.9 is
          stored as 203.0.113.0.
        </li>
        <li>The owner of the link sees only the number of clicks.</li>
        <li>These records have no fixed deletion date.</li>
      </Section>

      <Section title="Server logs">
        <li>
          Every request to this site and to the short links is logged with the full IP address, the
          time, the address requested and the User-Agent. We use the logs to find faults and trace
          abuse.
        </li>
        <li>Logs are deleted after at most 30 days.</li>
      </Section>

      <Section title="In your browser">
        <li>A cookie that keeps you logged in. It expires after 7 days without use.</li>
        <li>A note that you have logged in on this browser, and your light or dark theme.</li>
      </Section>

      <Section title="Other companies involved">
        <li>
          Cloudflare: all traffic to this site passes through it, and it stores our encrypted
          backups.
        </li>
        <li>Amazon Web Services: hosts the server.</li>
        <li>
          Google Safe Browsing: for 7 days after a link is created, we send its full destination to
          Google to check for phishing and malware. This includes links created without an account.
        </li>
      </Section>

      <Section title="Deleting your data">
        <li>
          Email <a href={`mailto:${ABUSE_EMAIL}`}>{ABUSE_EMAIL}</a> from the address of your
          account. We reply to that address to check that the request is yours.
        </li>
        <li>
          We remove your email address, password hash and the destinations of your links. The links
          stop working. This can't be undone.
        </li>
        <li>
          Short codes and aliases are kept, so that nobody else can take over a link you have
          shared. Click records are kept too, unless you ask us to delete them.
        </li>
        <li>
          Backups still hold the old data until they expire, within 30 days. Until then we keep a
          note of your request, with your email address, so that restoring a backup doesn't bring
          the account back.
        </li>
        <li>
          For a link created without an account, send us the short link. We can take it down, but we
          can't tell who created it.
        </li>
      </Section>
    </article>
  );
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="grid gap-2">
      <h2>{title}</h2>
      <ul className="grid list-disc gap-1.5 pl-5">{children}</ul>
    </section>
  );
}
