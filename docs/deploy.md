# Deployment runbook

**English** | [繁體中文](deploy.zh-TW.md)

How the live service is built, deployed and operated: the API and short links at **<https://url.sanzero.me>**, the frontend at **<https://url-app.sanzero.me>**. Decisions and their reasoning are in the learning notes [`docs/learning/P4-06-cloud-vm-deployment.md`](learning/P4-06-cloud-vm-deployment.md) (deployment), [`docs/learning/B-16-backups-and-monitoring.md`](learning/B-16-backups-and-monitoring.md) (backups, restore, monitoring) and [`docs/learning/P5-06-deploy-frontend.md`](learning/P5-06-deploy-frontend.md) (the frontend).

## Topology

**Requests and deploys.** Everything runs on one EC2 `t4g.small` (ARM, 2 GB) in AWS `ap-southeast-2` with an Elastic IP. Solid arrows are requests, dotted ones are deploys:

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 480}}}%%
flowchart TB
    user(["Browser / curl"]) -->|HTTPS| cf["Cloudflare edge<br/>TLS for browsers · DDoS protection<br/>Always Use HTTPS (301)"]
    cf -->|"HTTPS :443 · Full (strict)"| sg

    subgraph vm["EC2"]
        sg{{"Security group<br/>443 ← Cloudflare prefix list<br/>22 ← admin IP only"}}
        nginx["nginx<br/>TLS with Cloudflare Origin CA<br/>realip · sets X-Forwarded-For/Proto · routes by Host"]
        sg --> nginx
        nginx -->|"url-app.sanzero.me<br/>HTTP :8080"| frontend["frontend<br/>nginx (non-root) + built app<br/>CSP · SPA fallback"]
        nginx -->|"url.sanzero.me<br/>HTTP :8080"| app["Spring Boot app"]
        app --> pg[("PostgreSQL 16")]
        app --> redis[("Redis 7")]
    end

    gha["GitHub Actions<br/>ubuntu-24.04-arm"] -.->|"push sha-&lt;short sha&gt;<br/>and latest"| ghcr[("GHCR<br/>url-shortener · url-shortener-frontend<br/>url-shortener-postgres")]
    ghcr -.->|"docker pull, by digest"| vm

    classDef edge fill:#fde68a,stroke:#b45309,color:#1f2937
    classDef service fill:#bfdbfe,stroke:#1d4ed8,color:#1f2937
    classDef data fill:#bbf7d0,stroke:#15803d,color:#1f2937
    classDef delivery fill:#e9d5ff,stroke:#7e22ce,color:#1f2937
    class cf,sg,nginx edge
    class frontend,app service
    class pg,redis data
    class gha,ghcr delivery
```

**Backups and monitoring.** The same instance, seen from its timers and from outside:

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 480}}}%%
flowchart TB
    subgraph vm["EC2"]
        pg[("PostgreSQL 16<br/>+ pgBackRest")]
        timers["systemd timers<br/>backup 20:00 UTC · health every 30 min"]
        timers -->|"start the backup,<br/>check WAL and links"| pg
    end

    pg -->|"WAL at least hourly<br/>full backup daily"| repo[("R2 url-shortener-backup<br/>pgBackRest repo, encrypted")]
    repo -->|"rclone copy<br/>after each backup"| vault[("R2 url-shortener-vault<br/>copies · bucket lock 14 days")]

    timers -->|"look up both roots<br/>and recent links"| sb["Google Safe Browsing<br/>Lookup API"]
    timers -->|pings| hc["Healthchecks.io<br/>daily-backup · vm-health<br/>abuse-signals · flagged-links"]
    ur["UptimeRobot<br/>every 5 min"] -->|"HEAD /readyz<br/>HEAD url-app /"| cf["Cloudflare edge"]
    cf --> vm

    classDef edge fill:#fde68a,stroke:#b45309,color:#1f2937
    classDef service fill:#bfdbfe,stroke:#1d4ed8,color:#1f2937
    classDef data fill:#bbf7d0,stroke:#15803d,color:#1f2937
    classDef monitor fill:#fbcfe8,stroke:#be185d,color:#1f2937
    class cf edge
    class timers service
    class pg,repo,vault data
    class hc,sb,ur monitor
```

| Layer | What it does | Where it is configured |
|---|---|---|
| Cloudflare | DNS `url` and `url-app` → A `<elastic-ip>`, both proxied (orange cloud); SSL/TLS mode **Full (strict)** (zone-wide); Always Use HTTPS. Email Routing forwards `abuse@sanzero.me` and `security@sanzero.me` to the admin's mailbox (catch-all off: any other address bounces); abuse reports sent to Cloudflare are forwarded to the account's abuse contact | Cloudflare dashboard, zone `sanzero.me` (Email → Email Routing); account abuse contact |
| Security group | Inbound 443 only from prefix list `cloudflare-ipv4` (`<prefix-list-id>`, 15 of max 20 entries); 22 only from the admin's IP | AWS console → EC2 → Security Groups |
| nginx | Terminates TLS (one Origin CA certificate for `url.sanzero.me` and `url-app.sanzero.me`, valid to 2041-12-16); trusts `CF-Connecting-IP` only from Cloudflare ranges; overwrites `X-Forwarded-For` and `X-Forwarded-Proto`. Serves `/.well-known/security.txt` itself on both hosts and redirects `https://url.sanzero.me/` to the frontend (`302`). When a browser opens a short link that answers `404`, `410` or `429`, it swaps the app's JSON for a page from `static/_err/`. Routes by `Host`: `url-app.sanzero.me` goes to the frontend, everything else to the app — the app's server block must stay first, because a request that matches no name goes to the first block | `docker/nginx/default.conf`, `docker/nginx/cloudflare-realip.conf`, `docker/nginx/tls.conf`, `docker/nginx/static/` |
| frontend | The built React app, served by nginx running as the `nginx` user: `index.html` for unknown paths, 404 for missing `/assets/` files, hashed assets cached for a year. Sends the Content-Security-Policy, `nosniff` and HSTS — they ship with the code and roll back with it. The API address is fixed at build time (`https://url.sanzero.me`); publishes no port | `frontend/Dockerfile`, `frontend/nginx.conf`, `frontend/.env.production` (baked into the image) |
| app | Trusts `X-Forwarded-*` only from private-network peers (`server.forward-headers-strategy: native`); publishes no port | `application.yaml` (baked into the image) |
| Compose | Production override: no build, no published PostgreSQL/Redis ports, 443 published, log rotation, WAL archiving. The three GHCR images (tag + digest) live in a file of their own, so a deploy changes a line or two | `docker-compose.yaml` + `docker-compose.prod.yaml` + `docker-compose.versions.yaml` |
| Backups | pgBackRest in the PostgreSQL image: WAL archived at least hourly, a full backup daily, 7 kept, encrypted before upload to R2 `url-shortener-backup`; each backup is then copied to the locked R2 `url-shortener-vault` | `docker/postgres/Dockerfile`, `docker-compose.prod.yaml`, `ops/backup/`, Cloudflare dashboard → R2 |
| Monitoring | UptimeRobot checks `/readyz` and the frontend from outside; the VM reports to Healthchecks.io, which alerts when a report fails or never arrives. The health run also counts anonymous links and looks up both roots in Google Safe Browsing | UptimeRobot and Healthchecks.io dashboards, `ops/backup/`; Google Cloud (Safe Browsing API key), Search Console |

## The VM

`<elastic-ip>`, `<instance-id>` and `<prefix-list-id>` are placeholders, because this repository is public. The real values are in the AWS console: EC2 → Elastic IPs, EC2 → Instances, VPC → Managed prefix lists.

- **Instance:** `<instance-id>` (`url-shortener`), Ubuntu 24.04 LTS (arm64), 20 GiB gp3, CPU credits **Standard** (no surplus charges), IMDSv2 required, no IAM role.
- **Account:** the "AWS (new)" experience — the Region (Sydney) is assigned from the contact country and cannot be changed without activating advanced features, which is irreversible. Free plan.
- **SSH:** `ssh -i ~/.ssh/url-shortener-aws ubuntu@<elastic-ip>`. If it suddenly times out, the admin's home IP has probably changed — update the port 22 rule.
- **Files on the VM** (`~/url-shortener/`, copied with `scp`, not a git checkout):

```
~/url-shortener/
├── docker-compose.yaml
├── docker-compose.prod.yaml
├── docker-compose.versions.yaml   # production-only versions: app, frontend, postgres, rclone; tag@digest
├── .env                     # VM only, -rw-------; never copied from a laptop
├── deploy-history.log       # no longer written (December 2026): the git history of docker-compose.versions.yaml replaced it
├── docker/
│   └── nginx/
│       ├── default.conf
│       ├── cloudflare-realip.conf
│       ├── tls.conf
│       ├── static/
│       │   ├── .well-known/security.txt
│       │   └── _err/            # 404.html, 410.html, 429.html: the pages a browser sees
│       └── certs/           # VM only, drwx------: origin.pem, origin.key
└── ops/
    ├── backup/
    │   ├── daily-backup.sh                       # pgBackRest full backup, then copy to the vault
    │   ├── vm-health.sh                          # WAL archiving + disk; new links + accounts; Safe Browsing
    │   ├── url-shortener-backup.service / .timer
    │   └── url-shortener-health.service / .timer
    └── journald/
        └── url-shortener.conf                    # how much of the journal is kept, and for how long: app and nginx log there
```

**Every file here comes from `main`, and `main` is what production runs.** A deploy is a pull request that changes `docker-compose.versions.yaml` ([Deploy a new version](#deploy-a-new-version)), and a restore copies these files from `main` ([Restore production](#restore-production)). Never copy them from `dev` or a feature branch.

Outside that directory: copies of the four unit files in `/etc/systemd/system/`, a copy of the journald file in `/etc/systemd/journald.conf.d/`, `/etc/url-shortener/healthchecks.env` (root, `-rw-------`: the Healthchecks.io ping URLs `HC_DAILY_BACKUP_URL`, `HC_VM_HEALTH_URL`, `HC_ABUSE_SIGNALS_URL` and `HC_FLAGGED_LINKS_URL`), and `/etc/url-shortener/safe-browsing.env` (root, `-rw-------`: `SAFE_BROWSING_API_KEY`, read only by `url-shortener-health.service`).

`.env` on the VM:

| Variable | Meaning |
|---|---|
| `COMPOSE_FILE=docker-compose.yaml:docker-compose.prod.yaml:docker-compose.versions.yaml` | Plain `docker compose …` reads all three files, the systemd scripts included. Without the third one compose stops: `service "postgres" has neither an image nor a build context specified`. **Run every `docker compose` command from `~/url-shortener`:** from a subdirectory (`docker/nginx/certs`, say) compose finds `docker-compose.yaml` upstairs but not this setting, falls back to the base file and its `:dev` images, and `nginx -t` passes without the TLS files mounted |
| `DB_NAME`, `DB_USER` | `urlshortener`. They name the database and the role inside the data directory, so a restored database needs the same ones |
| `DB_PASSWORD` | Generated on the VM (`openssl rand -base64 24`) |
| `JWT_SECRET` | Generated on the VM (`openssl rand -base64 32`); different from every other environment, so tokens never cross environments |
| `R2_ENDPOINT` | `<account id>.r2.cloudflarestorage.com`, **without** `https://`: pgBackRest wants a host name; compose adds `https://` for rclone |
| `BACKUP_R2_ACCESS_KEY_ID`, `BACKUP_R2_SECRET_ACCESS_KEY` | R2 token, Object Read & Write on `url-shortener-backup` only, no expiry. Used by pgBackRest and by rclone to read the repo |
| `BACKUP_CIPHER_PASS` | Encrypts every backup. Also kept in the password manager: without it no backup can be read |
| `VAULT_R2_ACCESS_KEY_ID`, `VAULT_R2_SECRET_ACCESS_KEY` | R2 token, Object Read & Write on `url-shortener-vault` only, no expiry |
| `BACKUP_BUCKET`, `VAULT_BUCKET` | Not set in production: the defaults are `url-shortener-backup` and `url-shortener-vault`. Only a restore rehearsal sets them, to its temporary buckets |

Compose reads the whole file before it runs any command, so a `${VAR:?}` missing from `.env` stops even `docker compose ps`: add new variables to `.env` **before** copying a compose file that uses them.

Registration is not in `.env`: `docker-compose.prod.yaml` pins `APP_REGISTRATION_ENABLED: "true"` (open since B-46), whatever the VM's `.env` says. The app's own default is closed, so a lost line closes registration instead of opening it. To close it, see [Close registration](#close-registration).

Anonymous link creation is pinned the same way: `docker-compose.prod.yaml` sets `APP_ANONYMOUS_LINKS_ENABLED: "true"` (on since P5-07), whatever the VM's `.env` says (the app's own default is off). Turning it off in a hurry is [Turn off anonymous links](#turn-off-anonymous-links); turning it back on is a pull request that changes that line.

The frontend's origin is pinned the same way: `docker-compose.prod.yaml` sets `APP_CORS_ALLOWED_ORIGINS: "https://url-app.sanzero.me"` (the app's own default allows no cross-origin requests at all). Change it only with the frontend's address, and only to exact origins: a wildcard or a trailing slash stops the app at startup, and `localhost` must never be listed here.

## Deploy a new version

A deploy is a pull request that changes the `app:` or `frontend:` line of `docker-compose.versions.yaml`, or both. Once it is merged, `main` says what production runs, and a restore can rebuild production from `main` alone. Before December 2026 the version lived only in the VM's `.env`: the 2026-11-30 rehearsal took the newest image instead, two weeks ahead of production.

1. Merge the change into `main`. CI runs `test` and `smoke` (`scripts/smoke.sh` against a fresh Compose stack); only when both pass does `image` build on an ARM runner and push `ghcr.io/san-zero/url-shortener:sha-<first 7 chars of the merge commit>` and `latest`. In parallel, `frontend-image` waits for `frontend` and `smoke` and pushes `ghcr.io/san-zero/url-shortener-frontend` with the same tags. Both run on every merge, whatever changed.
2. Check that the `image` and `frontend-image` jobs are green. The run's **Summary** shows two *Deploy values*, one per job: the `image:` lines for `docker-compose.versions.yaml`. Deploy the frontend line only if the merge changed something under `frontend/`, and the app line only if it changed the backend. Copy it from there — never look the digest up from the tag later: a GHCR tag can be pushed again (a re-run of the job, a stolen account), a digest cannot. Never `latest`.
3. The deploy pull request. `dev` must hold nothing but this one commit, or `main` would get code that is not in the image:

```bash
# laptop
git fetch
git switch dev && git pull
git log --oneline origin/main..dev      # must print nothing: everything on dev is already in main
# in docker-compose.versions.yaml, replace the app: and/or frontend: image line with the line from the Summary
git add docker-compose.versions.yaml
git commit -m "chore(deploy): app sha-NEWSHA"      # or: frontend sha-NEWSHA, app and frontend sha-NEWSHA
git push
```

Open a pull request from `dev` to `main` and merge it when `test` and `smoke` pass. The merge builds one more image, which is not used.

4. Copy the file from `main`, then start the new image:

```bash
# laptop
git switch main && git pull
scp -i ~/.ssh/url-shortener-aws docker-compose.versions.yaml ubuntu@<elastic-ip>:~/url-shortener/
```

```bash
# VM
cd ~/url-shortener
docker compose config --images | grep ghcr       # the app, frontend and postgres lines of docker-compose.versions.yaml
docker compose pull app frontend
docker compose up -d --wait                       # recreates what changed: the app ~20-30 s of downtime, the frontend a second or two
docker compose up -d --force-recreate nginx       # always, and always after the line above: a second or so of refused connections
docker compose ps --format '{{.Service}}  {{.Image}}  {{.Status}}' | grep -E '^(app|frontend) '   # the image lines from step 2; the app (healthy)
```

**nginx is recreated last on every deploy, even when its files did not change.** It looks up the addresses of `app` and `frontend` only when it starts, and recreating both in one `up` can swap them: on 2026-12-23 the app went from `172.18.0.4` to `.6` and the frontend from `.6` to `.4`. Both listen on 8080, so an nginx that was not recreated would send short links and the API to the frontend, which answers unknown paths, `/readyz` included, with `200` and its page: every short link is broken and UptimeRobot stays green. Having nginx look the addresses up again by itself is B-40.

The last line shows the image that is running, not the one the files name. Step 5 cannot tell the two apart whenever the new version answers its checks the same way as the old one: in December 2026 the files were copied from `main` before the deploy pull request was merged, the app was recreated on the old image, and every check in step 5 still passed.

If the merge also changed files under `docker/nginx/` or `ops/`, or another compose file, copy them too: [Change nginx, compose or ops files](#change-nginx-compose-or-ops-files). Run that section's `nginx -t` before the `up` lines above. Copy them together with this file and in the same session: a `default.conf` that proxies to a service the VM's compose files do not run yet stops nginx at startup, and both sites with it.

5. Verify from outside — a real redirect, not just health (a wrong Redis host still reports healthy):

```bash
curl -sS https://url.sanzero.me/readyz                                    # {"status":"UP"}; an HTML page means nginx was not recreated last (step 4)
curl -s -o /dev/null -w '%{http_code}\n' https://url.sanzero.me/hello     # 302
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://url.sanzero.me/api/auth/register \
  -H 'Content-Type: application/json' -d '{}'                                                         # 400
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://url.sanzero.me/api/urls \
  -H 'Content-Type: application/json' -d '{}'                                                         # 400
curl -s -o /dev/null -w '%{http_code}\n' https://url-app.sanzero.me/login                               # 200
curl -s -D - -o /dev/null https://url-app.sanzero.me/login | grep -ci -E 'content-security-policy|strict-transport|nosniff'   # 3
```

```bash
# VM, ~/url-shortener
docker compose exec app printenv APP_REGISTRATION_ENABLED     # true
```

Use GET, not `curl -I`: the security rules permit only GET on short codes, so a HEAD request gets `401` (B-18). The last two lines check the frontend through Cloudflare: its page, and its three security headers — a missing header breaks nothing visible, so only a check finds it. After a frontend deploy, also open <https://url-app.sanzero.me> in Chrome with DevTools → Console filtered on `Refused`, log in, open the expiry list and create a link: a CSP that blocks something shows up only there.

The register check sends an empty body, so it never creates an account. Its `400` only shows that the endpoint answers: validation runs before the registration switch, so the answer is the same when registration is closed. The switch is what the `printenv` line shows, read from the running container. `false` means registration is closed: unless that was on purpose ([Close registration](#close-registration), and then `main` says so too), find out why.

The `POST /api/urls` check does show its switch. Anonymous links are on in production (P5-07): a request with no `Authorization` header and an empty body passes the security rule and stops at validation, so `400` (`/problems/validation-error`) means anonymous creation is on and nothing was written. A `401` means it is off: unless it was turned off on purpose ([Turn off anonymous links](#turn-off-anonymous-links), and then `main` says so too), the VM's files no longer say what `main` says — find out why. Never send a valid body here: a `201` would leave a link on every deploy. Each run spends one of your address's anonymous tokens (five, one back per hour).

These checks cover only what CI cannot see: Cloudflare, the origin certificate, the production override and the VM. The full main flow already ran against this commit in CI (`image` waits for `smoke`), and it must not run here: every run of `scripts/smoke.sh` would leave an account and two links in the production database.

6. If a check fails, [roll back](#roll-back).

There is a short outage on every deploy: one app instance, recreated in place. The git history of `docker-compose.versions.yaml` is the deploy log.

## Roll back

Production first, then `main`:

1. On the laptop, `git log -p -- docker-compose.versions.yaml` shows every deploy; take the `app:` or `frontend:` line from the change before the one you are rolling back. The frontend calls the API of the app it was built with: never roll the app back past `sha-2cef2e2` (the first deployed release with the refresh-token cookie and CORS for `url-app`) while the frontend runs — login on `url-app` would stop working. When in doubt, roll both back to a pair that was deployed together.
2. On the VM, put that line into `docker-compose.versions.yaml`, then run the `pull` line and both `up` lines of step 4 (nginx last) and the checks of step 5. The pull goes by digest, so you get exactly the image that ran before, even if its tag was pushed again. It is still on GHCR (and usually still on the VM: `docker image ls --digests ghcr.io/san-zero/url-shortener`); if it was deleted from GHCR, the pull fails instead of fetching something else. A rollback cannot undo a Flyway migration that already ran — migrations are append-only, so a release with a schema change needs a forward fix instead. Never roll the app back past the release that added `users.suspended_at` (V7) while any account is suspended: an older app ignores the column, and the account works again. Nor past `sha-5be7420` while registration is open: an older app knows the registration switch but has none of the account limits and no 15-character password rule, and nothing reports an error. If you have to, [close registration](#close-registration) first.
3. The same day, make `main` agree: commit the same line on `dev` (`chore(deploy): roll back app to sha-OLDSHA`) and merge it as in step 3 of the deploy. Until then `main` is wrong about production, and a restore would bring back the release you just removed.

## Change nginx, compose or ops files

These files are not in the image. Like everything on the VM they come from `main`: merge the change first, then copy from a checkout of `main` (`git switch main && git pull`):

```bash
# laptop, repo root, on main
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml docker-compose.prod.yaml docker-compose.versions.yaml ubuntu@<elastic-ip>:~/url-shortener/
scp -i ~/.ssh/url-shortener-aws docker/nginx/*.conf ubuntu@<elastic-ip>:~/url-shortener/docker/nginx/
scp -r -i ~/.ssh/url-shortener-aws docker/nginx/static ubuntu@<elastic-ip>:~/url-shortener/docker/nginx/
scp -i ~/.ssh/url-shortener-aws ops/backup/* ubuntu@<elastic-ip>:~/url-shortener/ops/backup/
scp -i ~/.ssh/url-shortener-aws ops/journald/url-shortener.conf ubuntu@<elastic-ip>:~/url-shortener/ops/journald/
```

Copy `static` as a directory, never `static/*`: the shell's `*` skips names that start with a dot, such as `.well-known/`. Compose mounts that directory into nginx; if it is missing on the VM, Docker creates it empty and owned by root at the next `up`. nginx then starts, `security.txt` answers `404`, a browser gets `404` instead of `410` for an expired link (the page itself is missing), and the next `scp` stops with `Permission denied`: run `sudo rm -r ~/url-shortener/docker/nginx/static` on the VM, then copy again.

```bash
# VM
cd ~/url-shortener
docker compose run --rm --no-deps nginx nginx -t   # checks the new files in a throwaway container before touching the live one
docker compose up -d --force-recreate nginx
```

Check with `run`, not `exec`: the running container may still see the old file. nginx resolves every name in `proxy_pass` when it starts, so a service it proxies to must already run: when a change adds one (as P5-06 added `frontend`), deploy its image and start it first (`docker compose up -d --wait <service>`), then `nginx -t`. Otherwise both the check and the recreated nginx stop with `host not found in upstream`, and the recreated one takes every site down. Recreate rather than `restart` or `nginx -s reload`: a single-file bind mount keeps pointing at the old file once an editor or copy tool replaces it.

A changed unit file only takes effect once it is copied and reloaded:

```bash
# VM
cd ~/url-shortener/ops/backup
systemd-analyze verify ./url-shortener-*.service ./url-shortener-*.timer
sudo cp url-shortener-*.service url-shortener-*.timer /etc/systemd/system/
sudo systemctl daemon-reload
```

A script or unit file that reads a new variable or environment file needs it before either is copied: add the variable to its file under `/etc/url-shortener/`, or create the new file there (`sudo install -m 600 /dev/null …`, then `sudo nano …`). The timer runs whatever is on disk at the next `:00` or `:30`, and a script missing a variable stops before it pings: its checks go red once their grace period ends. Copy the script and the unit file in one go, then run the service once (`sudo systemctl start url-shortener-health.service`): it checks the change now, and its ping covers a timer run that fell between the two copies.

A changed `ops/journald/url-shortener.conf` takes effect once it is installed and journald restarted. The containers keep running, and keep logging:

```bash
# VM
sudo install -D -m 644 ~/url-shortener/ops/journald/url-shortener.conf /etc/systemd/journald.conf.d/url-shortener.conf
sudo systemctl restart systemd-journald
systemd-analyze cat-config systemd/journald.conf | grep -E '^[A-Z]'     # every key of the file; Ubuntu's own ForwardToSyslog=yes comes first, and the last one wins
journalctl -u systemd-journald -n 20 --no-pager -o cat | grep 'max 2.0G'   # one line or more
```

Long commands pasted from a chat or a web page sometimes arrive split in two. The second half then runs as a separate command, and the `exit=` printed after it belongs to that half. Put one option per line with a trailing `\`.

## Backups

Only PostgreSQL is backed up. Redis is a cache rebuilt from PostgreSQL; `.env` and the origin certificate are secrets that can be regenerated, and every extra copy is one more place for them to leak.

| | |
|---|---|
| Tool | pgBackRest, installed in the PostgreSQL image (`docker/postgres/Dockerfile`). It has to be there: PostgreSQL runs `archive_command` in its own container |
| WAL | Archived as each segment fills, and at least hourly while there is any activity (`archive_timeout=3600`): **RPO 1 hour** |
| Full backups | Daily at 20:00 UTC (04:00 Asia/Taipei) by `url-shortener-backup.timer`; 7 kept (`repo1-retention-full`), so any point of the last ~7 days can be restored. `Persistent=true` runs a missed backup after boot |
| Encryption | Client-side `aes-256-cbc` before upload. The passphrase is `BACKUP_CIPHER_PASS`, also in the password manager. It cannot be switched on or off for an existing repository |
| Repository | R2 `url-shortener-backup`, path `/repo`. No bucket lock and no lifecycle rule: pgBackRest's `expire` is the only thing that deletes there, and it updates `backup.info` when it does |
| Vault | After each backup, `vault-copy` (rclone, compose profile `backup`) copies the whole repository to `url-shortener-vault/<UTC timestamp>/`. It only ever writes new keys, so the bucket lock (whole bucket, 14 days) never blocks it; a lifecycle rule deletes copies after 15 days |
| Safety valve | `archive-push-queue-max=4GiB`: when archiving keeps failing, WAL beyond 4 GiB is dropped, so the disk never fills and PostgreSQL keeps running. Point-in-time restore is broken from that moment until the next full backup |
| Size | 29.8 MB database → 3.9 MB backup set; a full backup takes about 15 s, the vault copy about 10 s (`repo1-bundle=y`; without bundling the same backup was ~1000 objects and 8 minutes) |

**Why the vault:** the token on the VM can delete everything in the repository (Code Spaces, 2014). Locking the repository itself does not work: pgBackRest rewrites `backup.manifest.copy`, `backup.info` and `archive.info`, and R2 refuses to overwrite a locked object (`409 ObjectLockedByBucketPolicy`, tested on 2026-11-08). The lock only stops deletion: someone in control of the VM can still stop the copies and wait 14 days, so `daily-backup` on Healthchecks.io must keep firing. Keep 2FA on the Cloudflare account — it can remove the lock rule.

Check the state:

```bash
# VM
cd ~/url-shortener
docker compose exec -u postgres postgres pgbackrest info          # status: ok, up to 7 full backups
systemctl list-timers 'url-shortener-*'
journalctl -u url-shortener-backup.service --since today --no-pager -o cat
docker compose run --rm -T vault-copy lsd target:                 # vault copies, one directory per backup
```

`pgbackrest info` and `pgbackrest verify` exit `0` even when the output says `status: error`: read the output.

Take a backup by hand before a migration or any risky change:

```bash
sudo systemctl start url-shortener-backup.service    # same path as the timer, Healthchecks.io pings included
```

Do not run `daily-backup.sh` directly: the ping URL only exists in the service's environment, so the script stops at its first check. `Ctrl+C` on `docker compose exec … pgbackrest backup` stops the client, not pgBackRest inside the container — the backup finishes anyway.

## Restore

| Situation | Method |
|---|---|
| A logical mistake: a wrong `DELETE` or `UPDATE`, a bad migration | Restore into a **side container** at a point just before the mistake, then copy the lost rows back into production. Everything written since keeps existing |
| Production data is gone: lost volume, lost VM | Restore production itself to the latest point ([Restore production](#restore-production), rehearsed on 2026-11-30) |

Rules for every restore:

- **Use only what the password manager holds:** the restore token (Object Read only, both buckets, no expiry) and the passphrase. That is all you have when the VM is gone. The token never goes into `.env` or onto any disk: it exists only in `/dev/shm/restore.env` (RAM) while you restore, and you delete that file at the end. On disk it would outlive the restore (snapshots, old volumes, file backups), and it never expires.
- **Use production's image**: the `postgres:` line of `docker-compose.versions.yaml` on `main`. A physical backup is not portable across CPU architectures or glibc versions (collation): the laptop is amd64. Never take it from the newest run's Summary: the newest build is not necessarily what production ran. Another build of the same Dockerfile is acceptable only when the base is identical: compare `docker image inspect -f '{{range .RootFS.Layers}}{{println .}}{{end}}'` of both images; only the last layer (our `RUN apt-get install pgbackrest …`) may differ. The output ends with an empty line.
- **A side container must not archive** — no `archive_mode` or `archive_command`. After promotion it is a new timeline of the same database; its WAL in the repository would make later restores follow it (`recovery_target_timeline = latest`). The read-only token is the second guard.
- **After restoring production, advance the short-code sequence before reopening.** Codes issued after the restore point are already out in the world; without this they are issued again and old links silently redirect to new targets. Restoring to "latest" needs it too: up to an hour of WAL may not have been archived. Custom aliases created in that window cannot be protected.

```sql
SELECT setval('urls_id_seq', (SELECT last_value FROM urls_id_seq) + 10000);
```

### Restore into a side container

Rehearsed on 2026-11-08 (B-16): a named restore point, then three clicks, then a restore that came back with the count from before the clicks.

```bash
# VM. Values from the password manager; /dev/shm is RAM, gone after a reboot
install -m 600 /dev/null /dev/shm/restore.env && nano /dev/shm/restore.env   # create it with the right mode first: nano leaves no file if you quit without saving
```

```
PGBACKREST_STANZA=main
PGBACKREST_PG1_PATH=/var/lib/postgresql/data
PGBACKREST_REPO1_TYPE=s3
PGBACKREST_REPO1_PATH=/repo
PGBACKREST_REPO1_S3_BUCKET=url-shortener-backup
PGBACKREST_REPO1_S3_ENDPOINT=<account id>.r2.cloudflarestorage.com
PGBACKREST_REPO1_S3_REGION=auto
PGBACKREST_REPO1_S3_URI_STYLE=path
PGBACKREST_REPO1_S3_KEY=<restore token: access key id>
PGBACKREST_REPO1_S3_KEY_SECRET=<restore token: secret>
PGBACKREST_REPO1_CIPHER_TYPE=aes-256-cbc
PGBACKREST_REPO1_CIPHER_PASS=<passphrase>
```

```bash
IMG=$(grep -o 'ghcr.io/san-zero/url-shortener-postgres:[^[:space:]]*' docker-compose.versions.yaml); echo "$IMG"   # production's tag@digest; docker pulls by the digest
docker run --rm -u postgres --env-file /dev/shm/restore.env "$IMG" pgbackrest info   # proves the token and the passphrase
docker volume create pg-restore
docker run --rm -u postgres \
  --env-file /dev/shm/restore.env \
  -v pg-restore:/var/lib/postgresql/data \
  "$IMG" \
  pgbackrest restore \
  --type=time \
  --target="2026-11-08 18:10:00+00" \
  --target-action=promote
docker run -d --name pg-restore \
  --env-file /dev/shm/restore.env \
  -v pg-restore:/var/lib/postgresql/data \
  "$IMG"
docker logs pg-restore 2>&1 | grep -E 'recovery stopping|selected new timeline|ready to accept connections'
docker exec -it -u postgres pg-restore psql -U urlshortener -d urlshortener   # DB_USER / DB_NAME
```

- **Target:** `--type=time --target="<UTC time>"`, or a point named beforehand with `SELECT pg_create_restore_point('name');` and `--type=name --target=name`. Without `--type`, recovery replays every archived WAL segment.
- `docker volume create` returns an existing volume without complaint, and pgBackRest refuses a non-empty directory (`[040] … contains files`): remove the volume to start over.
- **From the vault** (the repository was deleted): `PGBACKREST_REPO1_S3_BUCKET=url-shortener-vault` and `PGBACKREST_REPO1_PATH=/<UTC timestamp>`; the restore token reads both buckets. A copy holds the WAL up to the moment it was made.
- **Clean up:** `docker rm -f pg-restore && docker volume rm pg-restore && rm /dev/shm/restore.env`.

### Restore production

For a lost VM or a lost PostgreSQL volume. **Rehearsal** marks what a rehearsal does differently: production keeps running while a throwaway VM restores its backup. Write down the UTC time (`date -u +%T`) at the start of each step; the total is the RTO. Rehearsed on 2026-11-30 on a fresh VM: **62 minutes**, about 20 of them spent on problems this section now prevents.

**A rehearsal must not write to anything production uses.** Production and the rehearsal VM share no network, only outside services. Rehearsal WAL or backups in the repository would make later restores follow the rehearsal's timeline and let `expire` delete production's backups; a rehearsal ping on a production Healthchecks.io URL would report "success" for production. So the rehearsal VM gets no production write token and no production ping URL, only the read-only restore token. It gets no Elastic IP and no DNS record either.

You need:

- From the password manager: the restore token, `BACKUP_CIPHER_PASS`, the GHCR pull token, the takedown log.
- Logins: AWS, Cloudflare (R2, Origin CA), Healthchecks.io.
- On the laptop: the SSH key, and the repo on `main` (`git switch main && git pull`). `main` is what production ran: every image pinned by digest (nginx and Redis in `docker-compose.yaml`, the rest in `docker-compose.versions.yaml`), and every file the VM needs. Never take an image from the newest CI run's Summary: in the rehearsal it was two weeks ahead of production.

Two R2 tokens end up on this VM. Keep them apart: the wrong one in `restore.env` fails with `403 AccessDenied` and does not say which token it was.

| File | Token | What it reaches |
|---|---|---|
| `/dev/shm/restore.env` (step 4) | The read-only restore token | Production's repository, read only |
| `.env` (step 3) | Real restore: the new backup and vault tokens. Rehearsal: the temporary token | This VM's own repository and vault |

**1. A new VM.** Same as [The VM](#the-vm): `t4g.small`, Ubuntu 24.04 LTS arm64, 20 GiB gp3, IMDSv2 required, **credit specification Standard** (a `t4g` launches as Unlimited, which bills for extra CPU). A real restore reuses the security group; a **rehearsal** gets its own: port 22 from the admin IP only, nothing else. Then Docker, on the VM:

```bash
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list
sudo apt-get update && sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-compose-plugin jq
sudo usermod -aG docker ubuntu    # log out and back in
mkdir -p ~/url-shortener/docker/nginx ~/url-shortener/ops/backup ~/url-shortener/ops/journald ~/url-shortener/scripts
```

From the laptop, repo root, on `main` (`<vm>` is the new instance's public IP):

```bash
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml docker-compose.prod.yaml docker-compose.versions.yaml ubuntu@<vm>:~/url-shortener/
scp -i ~/.ssh/url-shortener-aws docker/nginx/*.conf ubuntu@<vm>:~/url-shortener/docker/nginx/
scp -r -i ~/.ssh/url-shortener-aws docker/nginx/static ubuntu@<vm>:~/url-shortener/docker/nginx/
scp -i ~/.ssh/url-shortener-aws ops/backup/* ubuntu@<vm>:~/url-shortener/ops/backup/
scp -i ~/.ssh/url-shortener-aws ops/journald/url-shortener.conf ubuntu@<vm>:~/url-shortener/ops/journald/
scp -i ~/.ssh/url-shortener-aws scripts/smoke.sh ubuntu@<vm>:~/url-shortener/scripts/    # rehearsal only
```

Then install the journald file, before any container starts: the commands are in [Change nginx, compose or ops files](#change-nginx-compose-or-ops-files). Without it the journal keeps its defaults: no time limit on the client addresses in it, and lines dropped when many arrive at once ([Logs](#logs)).

**2. New credentials.**

| | Real restore | Rehearsal |
|---|---|---|
| R2 tokens | A new backup token and a new vault token, scoped as in the `.env` table. Delete the old two: they were on the lost VM | Two temporary buckets without lock or lifecycle rule (for example `url-shortener-rehearsal-backup` and `-vault`) and one token (R2 → Manage API tokens), Object Read & Write on those two buckets only |
| Healthchecks.io | The existing checks: copy all four ping URLs from the dashboard | Four temporary checks |
| Origin certificate | A new Origin CA certificate (SSL/TLS → Origin Server) for exactly `url.sanzero.me` and `url-app.sanzero.me` — remove the form's default `*.sanzero.me` and `sanzero.me`; revoke the old one | Self-signed; nothing connects through Cloudflare |
| GHCR pull token | The one in the password manager. Once the site is back, replace it: the old VM held it too ([Expiry dates](#expiry-dates) has the steps) | The one in the password manager: it can only read images |
| Safe Browsing API key | The one in the password manager. Once the site is back, replace it: the old VM held it too. In Google Cloud (APIs & Services → Credentials), create a key restricted to the Safe Browsing API, update the password manager and `safe-browsing.env`, then delete the old key | The one in the password manager: it can only look URLs up |

```bash
# VM
docker login ghcr.io -u <GitHub user>    # the pull token as password
install -d -m 700 ~/url-shortener/docker/nginx/certs
cd ~/url-shortener/docker/nginx/certs
nano origin.pem && nano origin.key && chmod 600 origin.*      # real restore: paste from Cloudflare
openssl req -x509 -newkey rsa:2048 -nodes -days 7 -subj /CN=url.sanzero.me \
  -keyout origin.key -out origin.pem && chmod 600 origin.*    # rehearsal
```

**3. A new `.env`** with every variable in the [`.env` table](#the-vm). Create it with the right mode before writing anything into it:

```bash
# VM
cd ~/url-shortener
install -m 600 /dev/null .env && nano .env
```

Points that differ from a normal setup:

- `DB_NAME` and `DB_USER` are `urlshortener`, the restored database's; `DB_PASSWORD` is new (step 5 sets it).
- `JWT_SECRET` is new. That ends every access token; refresh tokens are checked against the database, not the secret, so step 6 revokes them.
- **Rehearsal:** also `BACKUP_BUCKET` and `VAULT_BUCKET` set to the temporary buckets, and the temporary token in both `BACKUP_R2_*` and `VAULT_R2_*`. `scripts/smoke.sh` needs registration and anonymous links open. Normally `docker-compose.prod.yaml` on `main` already sets both `APP_REGISTRATION_ENABLED` and `APP_ANONYMOUS_LINKS_ENABLED` to `"true"`, and nothing more is needed. Only if one of them is `"false"` there (after an emergency closure), add the override below. It exists only on this VM: never copy it to production. Write it with `printf`: a pasted heredoc can lose its leading spaces, and YAML then reads `app:` as a sibling of `services:`.

```bash
# VM, rehearsal only, and only if one of the two switches is "false" on main
printf '%s\n' \
  '# Rehearsal VM only: opens registration and anonymous links for scripts/smoke.sh. Never copy to production.' \
  'services: {app: {environment: {APP_REGISTRATION_ENABLED: "true", APP_ANONYMOUS_LINKS_ENABLED: "true"}}}' \
  > docker-compose.rehearsal.yaml
# in .env:
# COMPOSE_FILE=docker-compose.yaml:docker-compose.prod.yaml:docker-compose.versions.yaml:docker-compose.rehearsal.yaml
```

Check before going on:

```bash
# VM
cut -d= -f1 .env | sort                        # names only: compare with the .env table
docker compose config --quiet && echo ok
docker compose config --images | grep ghcr     # the app, frontend and postgres lines of docker-compose.versions.yaml
docker compose config | grep -E 'APP_(REGISTRATION|ANONYMOUS_LINKS)_ENABLED'  # rehearsal: both "true"
```

**4. Restore into the compose volume, then recover with archiving held.** Write `/dev/shm/restore.env` as in [Restore into a side container](#restore-into-a-side-container), with the **read-only restore token** (not the one in `.env`) and one change: `PGBACKREST_PG1_PATH=/var/lib/postgresql/data/pgdata` (compose's `PGDATA`).

```bash
# VM. /dev/shm is RAM, gone after a reboot
install -m 600 /dev/null /dev/shm/restore.env && nano /dev/shm/restore.env
```

```bash
# VM
cd ~/url-shortener
IMG=$(grep -o 'ghcr.io/san-zero/url-shortener-postgres:[^[:space:]]*' docker-compose.versions.yaml); echo "$IMG"
docker run --rm -u postgres --env-file /dev/shm/restore.env "$IMG" pgbackrest info   # status: ok, and the newest backup and WAL = the restore point
docker compose create postgres          # creates the volume url-shortener_postgres_data, labelled as compose's
docker run --rm -u postgres \
  --env-file /dev/shm/restore.env \
  -v url-shortener_postgres_data:/var/lib/postgresql/data \
  "$IMG" \
  pgbackrest restore                    # no --type: everything archived (latest)
docker run -d --name pg-recover \
  --env-file /dev/shm/restore.env \
  -e PGDATA=/var/lib/postgresql/data/pgdata \
  -v url-shortener_postgres_data:/var/lib/postgresql/data \
  "$IMG" \
  postgres -c archive_mode=on -c archive_command=false
docker logs pg-recover 2>&1 | grep -E 'redo done|selected new timeline|ready to accept connections|FATAL'   # repeat until "ready to accept connections"
docker stop pg-recover && docker rm pg-recover
```

Read the `info` output, not its exit code (it is `0` even for `status: error`). A wrong passphrase shows there as `unable to load info file … backup.info`, while `restore` would only say `no backup set found to restore`, which looks like the backups are gone. `restore` may print `WARN: unknown group 'root' in backup manifest mapped to current group` and still exit `0` (seen in the rehearsal; the database worked). A restore that fails partway leaves files behind, and the next attempt stops with `[040] … contains files`: run `docker compose rm -f postgres && docker volume rm url-shortener_postgres_data`, then start again from `docker compose create postgres`.

`redo done at …` says where in the WAL recovery stopped. The log adds `last completed transaction was at log time …` only when a transaction was replayed after the backup; without it, step 5's queries show the newest data that survived.

Why a separate container: recovery fetches WAL with `restore_command = 'pgbackrest archive-get %f "%p"'`, which carries no repository options, so it reads whichever repository the running container is configured for. In compose that is the VM's own repository. On a rehearsal VM, that is the empty temporary bucket, and PostgreSQL stops with `could not locate required checkpoint record`. `pg-recover` reads production's repository with the read-only token instead. Its `archive_command=false` keeps the new timeline's `.history` file and any new WAL waiting (`.ready`) until step 5 archives them with the VM's own settings. With `archive_mode=off` the `.history` file would never be archived, and nothing would complain: `pgbackrest check` and the next backup both pass. A later restore from a backup taken before this one would then stay on the old timeline without a word, losing everything since, and reuse the new timeline's number. Both cases tested on a throwaway PostgreSQL with a local repository (2026-11-29); in the rehearsal, `pg_wal/archive_status` held `00000002.history.ready` at this point.

**5. Start PostgreSQL with its own settings.**

```bash
# VM
docker compose up -d --wait postgres
docker compose exec -u postgres postgres pgbackrest stanza-create; echo "exit=$?"     # rehearsal only: the temporary bucket is empty
docker compose exec -u postgres postgres pgbackrest check; echo "exit=$?"             # an ERROR line means archiving is broken: stop here
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
SELECT max(created_at) FROM urls;            -- the newest data that survived: the restore point is after it
SELECT max(clicked_at) FROM click_events;
```

Then type `\password` on its own (not inside a pasted block) and enter the new `DB_PASSWORD`. `\password` sends only its hash, so the password is in no history.

**6. Repair the data before any traffic.** In the same psql session:

```sql
SELECT setval('urls_id_seq', (SELECT last_value FROM urls_id_seq) + 10000);
UPDATE refresh_tokens SET revoked_at = now() WHERE revoked_at IS NULL;   -- everyone logs in again
```

- The sequence: codes issued after the restore point are already out in the world.
- The refresh tokens: those revoked after the restore point (logout, reuse detection, a suspended account) are valid again. Revoking all of them costs one login per user; leaving them lets a stolen token work for up to 7 days.
- Then **replay the whole takedown log** from the password manager, oldest first, done or not. [Take down a link](#take-down-a-link), [Disable an account](#disable-an-account), [Lift a suspension](#lift-a-suspension) and [Delete an account](#delete-an-account) can be repeated safely, so there is no need to work out which entries came after the restore point. One exception: skip a *Disable an account* line whose account has a later *Lift a suspension* line — its step 2 would also deactivate the links created since — and run only the lift (no row → `ROLLBACK`, it was not suspended). Before a *Delete an account* line, and any earlier line with the same email, run `SELECT id, created_at FROM users WHERE email = lower('EMAIL');`: if `created_at` is later than the time of the deletion line, the person registered again, so skip those lines. Run only their SQL: skip `redis-cli DEL` and the `curl` (step 7 empties Redis). Paste `BEGIN` and the `UPDATE … RETURNING` first, and `COMMIT` only after reading the rows.

**7. Empty Redis.** A fresh VM's Redis is empty already; after a lost volume on a surviving VM it still holds links as they were before the restore, for up to 12 hours. The command is the same either way:

```bash
# VM
docker compose up -d --wait redis
docker compose exec redis redis-cli FLUSHDB      # OK
```

**8. Start the rest.**

```bash
# VM
docker compose up -d --wait
docker compose ps --format '{{.Name}}  {{.Image}}  {{.Status}}'
```

nginx shows no `(healthy)`: it has no health check, and it starts last, once the app is healthy.

**9. Check.**

- **Rehearsal:** on the VM, `bash scripts/smoke.sh` (it defaults to `http://127.0.0.1`, nginx's port 80): twenty-two `ok` lines: twelve for the main flow, four for the frontend, three for `security.txt` on both hosts and the short-link root's redirect, then three for the error page, the JSON behind it and `/favicon.ico` (a missing `static/` fails in the last six). It comes from `main`, so it matches the deployed image. Then a code from the takedown log: `curl -s --max-time 5 -o /dev/null -w '%{http_code}\n' http://127.0.0.1/CODE` gives `410`. If the log is empty, take down a test link of your own at least an hour before the rehearsal, so the takedown is archived.
- **Real restore:** never `smoke.sh` (every run writes an account and two links). First move the Elastic IP to the new instance (EC2 → Elastic IPs → Associate); DNS does not change. Then run step 5 of [Deploy a new version](#deploy-a-new-version), and add a code you know is deactivated (`410`) and `https://url.sanzero.me/.well-known/security.txt` (`200`).
- Either way, a `302` for a deactivated code means a missed step: if `SELECT is_active FROM urls WHERE short_code = 'CODE' OR custom_alias = 'CODE';` says `f`, Redis was not emptied (step 7); if `t`, the takedown log was not replayed (step 6).

**10. Backups running again.** The system has not recovered until it is backed up again.

```bash
# VM
sudo install -d -m 700 /etc/url-shortener
sudo install -m 600 /dev/null /etc/url-shortener/healthchecks.env
sudo nano /etc/url-shortener/healthchecks.env      # HC_DAILY_BACKUP_URL=…  HC_VM_HEALTH_URL=…  HC_ABUSE_SIGNALS_URL=…  HC_FLAGGED_LINKS_URL=…
sudo install -m 600 /dev/null /etc/url-shortener/safe-browsing.env
sudo nano /etc/url-shortener/safe-browsing.env     # SAFE_BROWSING_API_KEY=…
cd ~/url-shortener/ops/backup
systemd-analyze verify ./url-shortener-*.service ./url-shortener-*.timer
sudo cp url-shortener-*.service url-shortener-*.timer /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now url-shortener-backup.timer url-shortener-health.timer
sudo systemctl start url-shortener-backup.service    # full backup + vault copy: daily-backup turns green
sudo systemctl start url-shortener-health.service    # vm-health, abuse-signals and flagged-links turn green now instead of at the next :00 or :30
cd ~/url-shortener
docker compose exec -u postgres postgres pgbackrest info
rm /dev/shm/restore.env
```

`info` now reads this VM's repository: one full backup from today, and WAL on the new timeline (`00000002…`). The RTO ends when all four checks are green.

**After a rehearsal**, everything it created goes, because it holds a copy of real users' emails and password hashes:

- On the VM, empty the temporary buckets first: R2 deletes only an empty bucket. Type the bucket names; the `source:` and `target:` aliases would point at production's buckets on the production VM.

```bash
# VM, ~/url-shortener
sudo systemctl disable --now url-shortener-backup.timer url-shortener-health.timer
docker compose down                       # stops PostgreSQL, which would keep archiving into the bucket
docker compose run --rm vault-copy delete repo:url-shortener-rehearsal-backup
docker compose run --rm vault-copy delete vault:url-shortener-rehearsal-vault
```

- Terminate the instance and check that its volume is deleted too, then delete its security group.
- Delete both temporary buckets (a refusal means one is not empty), then the temporary R2 token and the four temporary checks.
- Record the date, the RTO and every step that differed from this section. Then fix this section, in both languages.

## Update nginx, Redis or rclone

These three images are not built here. Each is pinned by a full version tag and its digest: nginx and Redis in `docker-compose.yaml`, so CI's `smoke` runs exactly what production runs; rclone (`vault-copy`) in `docker-compose.versions.yaml`, because it runs only in production and `smoke` never starts it. Docker pulls by the digest; the tag is for people. Before December 2026 they were floating tags: with compose's default `pull_policy: missing` the VM kept whatever it had pulled first, while CI and every restore pulled the newest.

Dependabot (`docker-compose` ecosystem) opens one pull request per image on Mondays, once a new tag has existed for 7 days. It ignores nginx's minor and major versions (odd minors are mainline; moving to the next stable is in [Expiry dates](#expiry-dates)) and Redis majors (Redis 8 writes data files that 7 cannot read, so there is no way back). A rebuild that changes only the digest, such as an Alpine fix under the same tag, may get no pull request; the next patch version brings it.

1. Merge the Dependabot pull request into `dev` when `test` and `smoke` pass. Then open the pull request from `dev` to `main` as in step 3 of [Deploy a new version](#deploy-a-new-version): `git log --oneline origin/main..dev` must show only this change. One image per deploy, so a failure points at one change.
2. Copy the changed file from `main`:

```bash
# laptop
git switch main && git pull
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml ubuntu@<elastic-ip>:~/url-shortener/            # nginx or Redis
scp -i ~/.ssh/url-shortener-aws docker-compose.versions.yaml ubuntu@<elastic-ip>:~/url-shortener/   # rclone
```

3. On the VM, pull and recreate only that service:

```bash
# VM
cd ~/url-shortener
docker compose --profile backup config --images | grep -v '@sha256:'   # must print nothing; without --profile backup, vault-copy is left out

# nginx
docker compose pull nginx
docker compose run --rm --no-deps nginx nginx -t   # the new image with the current config, before touching the live one
docker compose up -d --wait nginx                  # a second or two of refused connections
docker compose exec nginx nginx -v                 # the new version

# Redis
docker compose pull redis
docker compose up -d --wait redis                  # redirects fail with 500 for a few seconds: only JSON errors from Redis are caught
docker compose exec redis redis-cli CONFIG GET save    # save and an empty value: no snapshots. With them, an unclean stop brings back the keys of deactivated links

# rclone
docker compose pull vault-copy                     # a profile-only service still pulls when named
sudo systemctl start url-shortener-backup.service  # a full backup and a vault copy with the new image
journalctl -u url-shortener-backup.service --since today --no-pager -o cat
```

4. For nginx and Redis, run the checks of step 5 of [Deploy a new version](#deploy-a-new-version): both sit on the request path. For rclone, the backup run above is the check.

A bare `docker compose pull` is harmless now: every image is pinned, so it fetches exactly what the files say and `up` recreates nothing. What can still change production is the files themselves — copy them only from `main`.

**Roll back:** `git log -p -- docker-compose.yaml` (or `docker-compose.versions.yaml` for rclone) shows the previous `image:` line. On the VM, put it back into the file and run the `pull` and `up` lines of step 3 for that service; the old digest is usually still on the VM (`docker image ls --digests nginx`). The same day, commit the same line on `dev` and merge it into `main`. Dependabot proposes the bad version again the next Monday: close that pull request and add the version to the image's `ignore` entry (`versions: ["1.30.9"]`) until a fixed one appears.

## Update the PostgreSQL image

Dependabot opens a pull request on Mondays when a newer `16.x-trixie` tag has existed for at least 7 days (`cooldown`). Major versions are ignored on purpose: PostgreSQL 17 cannot open a 16 data directory — that upgrade (`pg_upgrade` or dump and restore) is a project of its own.

1. Merge. The `Postgres image` workflow runs only when `docker/postgres/**` or its own file changes (or by hand: `workflow_dispatch`) and pushes `ghcr.io/san-zero/url-shortener-postgres:sha-<first 7 chars of the merge commit>`. The run's Summary shows the `postgres:` image line for `docker-compose.versions.yaml`.
2. Deploy it like an app release ([Deploy a new version](#deploy-a-new-version), steps 3 and 4), replacing the `postgres:` line instead (`chore(deploy): postgres sha-NEWSHA`). On the VM, after copying the file:

```bash
cd ~/url-shortener
sudo systemctl start url-shortener-backup.service                      # a fresh backup first
docker compose config --images | grep postgres                         # the new line
docker compose pull postgres
docker compose up -d --wait postgres                                   # restarts PostgreSQL: a few seconds of errors
docker compose ps --format '{{.Service}}  {{.Image}}  {{.Status}}' | grep postgres   # the new image line, (healthy)
docker compose exec -u postgres postgres pgbackrest check
```

If the base image moves to a new Debian release, glibc changes and with it the collation version: PostgreSQL then warns `collation version mismatch`. In every database run `REINDEX DATABASE …` and then `ALTER DATABASE … REFRESH COLLATION VERSION` (seen on a laptop going from Debian 12 to 13, glibc 2.36 → 2.41). Until then, indexes on text columns — the unique short codes, aliases and emails — may return wrong results.

## Monitoring and alerts

| Check | Tool | Alerts when |
|---|---|---|
| `url-shortener readyz` | UptimeRobot: `HEAD /readyz` from outside every 5 minutes | The site does not answer — Cloudflare, VM, nginx, app or PostgreSQL. Tested with a monitor on a non-existent host: the email arrived about 5 minutes after it was created; a real outage can take 5–10 minutes |
| `url-shortener frontend` | UptimeRobot: `HEAD https://url-app.sanzero.me/` from outside every 5 minutes | The frontend does not answer — its container is stopped (nginx then waits for the old address until it times out), the `url-app` server block is broken, the DNS record is gone, or a reissued origin certificate lacks `url-app.sanzero.me` (526). `/readyz` sees none of these. A VM outage triggers both monitors |
| `daily-backup` | Healthchecks.io: cron `0 20 * * *` UTC, grace 2 hours | The backup script reports `/fail`, starts and never finishes, or never reports (timer stopped, VM down) |
| `vm-health` | Healthchecks.io: every 30 minutes, grace 15 minutes | WAL archiving is failing (`last_failed_time` newer than `last_archived_time` in `pg_stat_archiver`), `/` is at least 80 % full, or no report |
| `abuse-signals` | Healthchecks.io: every 30 minutes, grace 15 minutes; reported by the same `vm-health.sh` run | In the last 24 hours: at least 30 anonymous links were created (`ANON_ALERT_COUNT`), at least 12 accounts registered (`ACCOUNT_ALERT_COUNT`), or accounts created at least 40 links (`ACCOUNT_LINK_ALERT_COUNT`). Also when a count fails, or no report. The email lists each problem on its own line |
| `flagged-links` | Healthchecks.io: every 30 minutes, grace 15 minutes; reported by the same `vm-health.sh` run | Google Safe Browsing lists `https://url.sanzero.me/`, `https://url-app.sanzero.me/`, or the destination of a live link created in the last 7 days (`LINK_CHECK_DAYS`), by an account or anonymously. Also when a lookup fails, or no report. The email names the short code, never the destination |

- **Archiving is checked directly, not through the disk:** with queue-max at 4 GiB and about 15 GB free, a broken archive never fills the disk — WAL is silently dropped instead.
- **Why 30 anonymous links:** one address can create at most 29 in a day (`rate-limit.anonymous-create`, 5 + 1 an hour), so 30 means at least two sources. Every row with `user_id IS NULL` created in the window counts, deactivated and expired ones too: it measures how fast links are being created, so taking links down does not turn the check green while the burst goes on. One address staying under 29 a day never trips it; that reaches you through `flagged-links` or as reports.
- **Why 12 accounts and 40 account links:** one address can register at most 11 accounts in a day (`rate-limit.register`, 5 + 1 every 4 hours; a deploy resets it), so 12 means at least two sources. One account can create 10 links in a day (`app.account-limits.links-per-day`), so 40 means at least four accounts. The two cover each other: 11 accounts from one address stay under the first limit, but their 110 links pass the second. Three accounts or fewer trip neither. When normal use reaches these numbers, raise them; when one of those limits changes, work them out again.
- **Three checks from one script:** Healthchecks.io emails only when a check turns Down. A burst keeps `abuse-signals` red for up to 24 hours (the window moves on); sharing one check, a WAL archiving failure or a flagged link in that time would send no email. The same goes inside `flagged-links`: until a flagged link is taken down the check stays red, and a second one sends no email. Take it down soon, then read the next report on Healthchecks.io.
- **What Safe Browsing is asked:** the two roots, which match only an entry for the whole host, and the destinations of recent links, up to 500 per request. A flag often appears days after a link is created, so each link is asked about again on every run for 7 days. A link flagged later than that, or a short link of ours that is itself flagged, reaches you only as a report ([Take down a link](#take-down-a-link)). The full destination URLs are sent to Google. The project's daily quota is shown only in Google Cloud (APIs & Services → Safe Browsing API → Quotas): check it before relying on this; a run every 30 minutes makes at least 48 requests a day. A failed lookup is a problem too (`cannot query Safe Browsing`): skipping it would let a revoked key or a disabled API silence the check for good. The key is restricted to the Safe Browsing API in Google Cloud and lives in `/etc/url-shortener/safe-browsing.env` (root, `-rw-------`, `SAFE_BROWSING_API_KEY=…`), which only `url-shortener-health.service` reads. The Lookup API is for non-commercial use; a commercial site would move to Web Risk. Search Console (Domain property `sanzero.me`) shows the same flags with details and is where to request a review, but Google does not promise an email for them: open it when this check reports a flag.
- The free UptimeRobot plan sends `HEAD`. `/readyz` and the frontend's `/` answer it with `200`; a short code answers `401` (B-18).
- **The ping URLs are secrets:** anyone holding one can report "success". They live in `/etc/url-shortener/healthchecks.env` and reach the scripts through `EnvironmentFile=`. Variable names may contain only letters, digits and `_`: systemd skips an invalid line and logs it whole, URL included. If a URL leaks, delete the check and create it again.
- A failure of Healthchecks.io itself never stops a backup (`/start` ping `|| true`).

Test an alert without breaking anything:

```bash
sudo systemd-run --wait --uid=ubuntu \
  -p EnvironmentFile=/etc/url-shortener/healthchecks.env \
  -p EnvironmentFile=/etc/url-shortener/safe-browsing.env \
  -E DISK_ALERT_PERCENT=1 \
  /home/ubuntu/url-shortener/ops/backup/vm-health.sh      # vm-health turns red, an email arrives
sudo systemd-run --wait --uid=ubuntu \
  -p EnvironmentFile=/etc/url-shortener/healthchecks.env \
  -p EnvironmentFile=/etc/url-shortener/safe-browsing.env \
  -E SAFE_BROWSING_CHECK_URLS=https://testsafebrowsing.appspot.com/s/phishing.html \
  /home/ubuntu/url-shortener/ops/backup/vm-health.sh      # flagged-links turns red, the email names Google's test page
sudo systemctl start url-shortener-health.service         # all back to green: the real counts and lookups work
```

`SAFE_BROWSING_CHECK_URLS` replaces the two roots with Google's test page, which is always flagged: the real key, the API and the email path are all exercised. Without the second `EnvironmentFile=` the script stops on its first lines and pings none of its checks: nothing changes on Healthchecks.io, which looks like a test that sent no alert. `systemd-run` then prints `status=1/FAILURE`; the reason, `SAFE_BROWSING_API_KEY is not set`, is only in the journal.

Not covered: Redis (not part of `/readyz`), the origin certificate's expiry (outside checks see Cloudflare's certificate, not ours), a destination flagged more than 7 days after its link was created, and harm that Safe Browsing does not list (a scam page, for example). Those last two reach you only as reports.

## Cloudflare IP ranges (two copies)

Cloudflare's ranges live in two places that must change together:

1. `docker/nginx/cloudflare-realip.conf` — whom nginx believes about the client IP. Regenerate with the command in its header.
2. The AWS prefix list `cloudflare-ipv4` — who may connect to 443. In CloudShell (Sydney):

```bash
aws ec2 get-managed-prefix-list-entries --prefix-list-id <prefix-list-id> --query 'Entries[].Cidr'
# add or remove with: aws ec2 modify-managed-prefix-list --prefix-list-id … --current-version N --add-entries Cidr=… / --remove-entries Cidr=…
```

A missing range does not open a hole: requests through it are either refused by the security group or attributed to Cloudflare's IP (shared rate-limit bucket). IPv6 ranges are not in the prefix list because the VM has no IPv6 address.

## Expiry dates

| Item | Expires | When it lapses |
|---|---|---|
| GHCR pull token (classic PAT, `read:packages` only) | 2027-02-28 | `docker compose pull` fails; running containers keep running. Create a new token, `docker login ghcr.io` on the VM, replace it in the password manager, then delete the old one on GitHub |
| Cloudflare Origin CA certificate (`url.sanzero.me`, `url-app.sanzero.me`) | 2041-12-16 | Cloudflare returns 526. Revoke and reissue in SSL/TLS → Origin Server if the key leaks; list both names, never the form's default `*.sanzero.me`. Replace it on the VM before revoking the old one: check `openssl s_client -connect 127.0.0.1:443 -servername url.sanzero.me </dev/null 2>/dev/null \| openssl x509 -noout -ext subjectAltName` on the VM after recreating nginx |
| AWS Free plan | 2027-05-07, or when the credits run out | The account closes unless upgraded to the Paid plan |
| R2 tokens: backup, vault, restore (read-only) | Never, on purpose | An expired backup token stops WAL archiving (`vm-health` alerts). Rotate the backup and vault tokens by hand: new token → `.env` → `docker compose up -d --wait postgres`. The restore token is never on disk: create a new one, replace it in the password manager, then delete the old one |
| nginx 1.30 (stable branch) | When nginx 1.32 is released, usually in April 2027 | 1.30 gets no more fixes, and Dependabot ignores minor versions. In a pull request, change the tag to `1.32.x-alpine` with its digest (`docker buildx imagetools inspect nginx:1.32.x-alpine`, the first `Digest:` line), and `frontend/Dockerfile`'s `FROM nginx:1.30-alpine` to `1.32-alpine` (tag only); let `smoke` run them, then deploy as in [Update nginx, Redis or rclone](#update-nginx-redis-or-rclone) and a frontend deploy |
| Spring Boot 4.1 (OSS support) | 2027-07-31 | No more free security fixes for the app. Dependabot ignores Boot and springdoc minor versions (`.github/dependabot.yml`) so it never proposes 4.2: remove both `semver-minor` lines and upgrade Boot and springdoc together in one pull request |
| `security.txt` (`Expires:` line) | 2027-12-01 | RFC 9116 treats a file past its `Expires` as stale, so reporters and tools may ignore it. In November 2027, change the date in `docker/nginx/static/.well-known/security.txt` in a pull request (less than a year ahead, as the RFC recommends), then copy the directory as in [Change nginx, compose or ops files](#change-nginx-compose-or-ops-files). nginx serves the new file at once: the whole directory is mounted, so no recreate is needed |
| Healthchecks.io ping URLs | Never | Recreate the check if a URL leaks |
| Safe Browsing API key | Never | Replace it if it leaks: in Google Cloud (APIs & Services → Credentials), create a key restricted to the Safe Browsing API, update the password manager and `/etc/url-shortener/safe-browsing.env`, then delete the old key. A deleted or disabled key turns `flagged-links` red (`cannot query Safe Browsing`) |

## Turn off anonymous links

Turn anonymous creation off when anonymous links are abused faster than they can be taken down one by one. Each trigger, and how it reaches you:

| Trigger | Signal |
|---|---|
| Several phishing or malware reports in a day | Email to `abuse@sanzero.me` (listed in the site's footer, the README and `security.txt`), or a report filed with Cloudflare and forwarded to the account's abuse contact |
| A burst of anonymous links to harmful destinations | `abuse-signals` email: `N anonymous links created in the last 24 hours (limit 30)`. The number alone proves nothing: list the links ([Anonymous links](#anonymous-links-list-them-find-who-created-one)) and look at the destinations before deciding |
| Google Safe Browsing flags `url.sanzero.me` or `url-app.sanzero.me` | `flagged-links` email: `flagged by Safe Browsing: https://…`, with the root URL. Browsers now warn on every link of that host: turn off first so no new ones appear, take the harmful links down, then request a review in Search Console → Security issues |
| Safe Browsing flags the destinations of several anonymous links | `flagged-links` email: `flagged by Safe Browsing: CODE (…)`. One flagged link is no reason to turn creation off: [take it down](#take-down-a-link) |

The app's `Anonymous link quota exhausted` warning is not a signal: it is logged only on the 1st and every 1000th refusal, and nobody reads it. `abuse-signals` counts the same links from the database instead.

The first report or flag of any kind is also the upgrade trigger for screening destinations at creation (B-11) and an admin takedown API: start that work once the incident is over.

Production first, then `main`, as in a rollback:

1. On the VM:

```bash
# VM
cd ~/url-shortener
sed -i 's/APP_ANONYMOUS_LINKS_ENABLED: "true"/APP_ANONYMOUS_LINKS_ENABLED: "false"/' docker-compose.prod.yaml
docker compose config | grep APP_ANONYMOUS_LINKS_ENABLED   # "false"
docker compose up -d --wait                                 # recreates the app only (~20-30 s of downtime)
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://url.sanzero.me/api/urls \
  -H 'Content-Type: application/json' -d '{"originalUrl":"https://example.com/"}'   # 401
```

A `201` means it is still on, and the check itself created a link that expires within 24 hours: take that one down too.

2. The same day, make `main` agree: the same change on `dev` (`fix(config): turn off anonymous links in production`), merged into `main`. Until then `main` says anonymous creation is on, and the next copy of the compose files from `main` — or a restore — turns it back on.

Links created before the switch keep redirecting until they expire (at most 24 hours); take down the reported ones with [Take down a link](#take-down-a-link).

Rehearsed on a throwaway local stack (2026-12-10), with a stand-in for the production line: the `sed` and `config` lines on a copy of `docker-compose.prod.yaml`; `up` recreated only the app; the anonymous `POST` went from `201` to `401`, and a link created before the switch still returned `302`. The app's own log was empty after the recreate; since B-50 its lines stay in the VM's journal.

## Close registration

Close registration when new accounts are abused faster than they can be suspended one by one. Each trigger, and how it reaches you:

| Trigger | Signal |
|---|---|
| A burst of new accounts, or of links made by accounts | `abuse-signals` email: `N accounts registered …` or the line about account links. The number alone proves nothing: list the accounts and their links ([Find the other accounts of the same person](#find-the-other-accounts-of-the-same-person), last query) before deciding |
| Safe Browsing flags links of several accounts | `flagged-links` email: `flagged by Safe Browsing: CODE (…)`. For a single account, [suspend it](#disable-an-account) instead |
| Google Safe Browsing flags `url.sanzero.me` or `url-app.sanzero.me` | `flagged-links` email with the root URL. Close registration and [turn off anonymous links](#turn-off-anonymous-links) together |

**Closing stops new accounts only.** Existing accounts still log in and create links, so suspend the abusive ones too ([Disable an account](#disable-an-account)). Anonymous creation has its own switch.

Production first, then `main`, as in a rollback:

1. On the VM:

```bash
# VM
cd ~/url-shortener
sed -i 's/APP_REGISTRATION_ENABLED: "true"/APP_REGISTRATION_ENABLED: "false"/' docker-compose.prod.yaml
docker compose config | grep APP_REGISTRATION_ENABLED        # "false"
docker compose up -d --wait                                  # recreates the app only (~20-30 s of downtime)
docker compose exec app printenv APP_REGISTRATION_ENABLED    # false
curl -sS https://url.sanzero.me/readyz                       # {"status":"UP"}
```

Then open <https://url-app.sanzero.me/register> and submit an email with a password of 15 characters or more: *Registration is temporarily closed.* If it creates an account instead, the switch did not take effect: go back to the `config` line, and [delete that account](#delete-an-account).

2. The same day, make `main` agree: the same change on `dev` (`fix(config): close registration in production`), merged into `main`. Until then `main` says registration is open, and the next copy of the compose files from `main` — or a restore — opens it again.

To reopen, make the opposite change on `dev`, merge it, and copy the file from `main`.

Rehearsed on a throwaway local stack (2026-12-31), with the production line in a stand-in file: `up` recreated only the app; a valid registration went from `201` to `403` (`/problems/registration-closed`) and wrote nothing; an empty body got `400` both times; an account made before the switch still logged in and created a link. The register page's message is covered by a frontend test, not by this rehearsal.

## Take down a link

There is no admin API: only a link's owner can deactivate it. To take down someone else's link (a phishing report, for example), deactivate it in the database **and** delete its cache keys. A link that is already cached keeps redirecting until its cache entry expires (up to 12 hours) even after the row is deactivated.

Anonymous links follow the same procedure: they have no owner, so nobody can deactivate them through the API. Don't wait for one to expire; that can take 24 hours.

Reports arrive by email: at `abuse@sanzero.me`, which the site's footer, the README and `security.txt` list, or from Cloudflare, which forwards reports filed with it to the account's abuse contact. A `flagged-links` alert names the code itself (`flagged by Safe Browsing: CODE (SOCIAL_ENGINEERING)`): take that link down the same way, without opening its destination in your own browser. Email Routing only forwards: a reply from your own mailbox shows that mailbox's address to the reporter.

**First add a line to the takedown log** in the password manager: the UTC time, the code, the reason and this section's name. Mark it `done` when the last check passes. Write the line before you start: a takedown that was done but never written is lost when the database is restored to an earlier point, while one written but not finished is completed by the replay ([Restore production](#restore-production), step 6).

```bash
# VM
cd ~/url-shortener
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
BEGIN;
UPDATE urls SET is_active = false WHERE short_code = 'CODE' OR custom_alias = 'CODE'
  RETURNING id, short_code, custom_alias;     -- exactly one row → COMMIT; anything else → ROLLBACK
COMMIT;
```

```bash
# both keys from the RETURNING row; skip the alias key when custom_alias is empty
docker compose exec redis redis-cli DEL url:v2:SHORT_CODE url:v2:ALIAS     # prints how many keys existed
curl -s -o /dev/null -w '%{http_code}\n' https://url.sanzero.me/CODE        # 410
```

The row stays and the code is never reused (soft delete, P4-04). Rehearsed on the local stack: after the `UPDATE` alone both codes still returned `302` from the cache; after the `DEL`, `410`.

### Anonymous links: list them, find who created one

```sql
-- live anonymous links, newest first (a deleted account keeps its row, so its links are not in this list)
SELECT short_code, original_url, created_at, expires_at
FROM urls
WHERE user_id IS NULL AND is_active AND expires_at > now()
ORDER BY created_at DESC
LIMIT 50;
```

The app logs one `Anonymous link created` line per anonymous link, with its `shortCode` and `requestId`; nginx logs the same request with the client IP first and `rid=<requestId>`:

```bash
# VM
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep 'Anonymous link created' \
  | jq -c 'select(.shortCode == "CODE") | {time: ."@timestamp", requestId}'
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager | grep 'rid=REQUEST_ID'     # the first field is the client IP
```

The trail goes back about 30 days, or less if the journal filled up first ([Logs](#logs)). A link that cannot be traced can still be taken down.

Rehearsed on a throwaway local stack (2026-12-10): the query listed the three anonymous links; `jq` found the `requestId` and it led to its nginx line (the commands now read the journal, B-50); the takedown above turned an anonymous link from `302` to `410`.

## Disable an account

There is no admin API. To block an account — someone creating phishing links, for example — suspend it with SQL (`users.suspended_at`, B-25), then deactivate every link it owns. **Never `DELETE` the user row:** `urls.user_id` is `ON DELETE SET NULL`, so the links would lose their owner — they would keep redirecting, and nothing would show who created them.

A suspended account cannot do anything that needs a login, from the moment step 1 commits: the app checks `suspended_at` at login, at every refresh and at every use of an access token. Logging in with the right password answers `403` (`/problems/account-suspended`) and the site shows where to write; a wrong password answers the usual `401`, so nobody else learns that the account exists. It stops the account, not the person: they can still create anonymous links like anyone else.

**First add a line to the takedown log** in the password manager: the UTC time, the email, the reason and this section's name. Mark it `done` when the last check passes. Write the line before you start: a takedown that was done but never written is lost when the database is restored to an earlier point, while one written but not finished is completed by the replay ([Restore production](#restore-production), step 6). The log is also the only place that says why: the row keeps only the time.

**1. Suspend the account and revoke its refresh tokens.** The check alone would block them only while the suspension lasts; a token that is not revoked works again once it is lifted.

```bash
# VM
cd ~/url-shortener
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
BEGIN;
UPDATE users SET suspended_at = COALESCE(suspended_at, now())   -- run again, it keeps the first time
  WHERE email = lower('EMAIL')
  RETURNING id, email, suspended_at;     -- exactly one row → go on; anything else → ROLLBACK
UPDATE refresh_tokens SET revoked_at = now()
  WHERE user_id = (SELECT id FROM users
                    WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL)
    AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now();   -- UPDATE n: its open logins; 0 is fine
COMMIT;
```

**2. Deactivate all of its links and delete their cache keys.** Suspending does not touch links: they keep redirecting until this step. As with a single link, a cached link keeps redirecting until its entry expires. For a stolen account whose owner's own links are harmless, skip this step and take down only the harmful ones ([Take down a link](#take-down-a-link)): nothing here can tell them apart afterwards.

The `UPDATE` touches only an account suspended in step 1, so a misspelled email or a skipped step 1 changes nothing and prints `0`. Keep the placeholder inside the quotes: an unquoted placeholder that matches a column name (`WHERE user_id = USER_ID`) compares the column with itself and matches every row — in a rehearsal it deactivated every user's links. That is why this step finds the account by its quoted email, not by an id.

```bash
# VM, ~/url-shortener; replace EMAIL inside the SQL
docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -AtX -v ON_ERROR_STOP=1' > /tmp/disable-keys.txt <<'SQL'
WITH d AS (
  UPDATE urls SET is_active = false
   WHERE user_id = (SELECT id FROM users
                     WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL)
  RETURNING short_code, custom_alias
)
SELECT 'url:v2:' || short_code FROM d
UNION ALL
SELECT 'url:v2:' || custom_alias FROM d WHERE custom_alias IS NOT NULL;
SQL
wc -l < /tmp/disable-keys.txt     # cache keys: one per link plus one per alias; 0 → no links, or check the email and step 1
xargs -r docker compose exec -T redis redis-cli DEL < /tmp/disable-keys.txt     # how many of them were cached
curl -s -o /dev/null -w '%{http_code}\n' "https://url.sanzero.me/$(head -1 /tmp/disable-keys.txt | cut -d: -f3)"   # 410
```

It covers every link the account owns, already deactivated ones included, so running it again is harmless.

### Find the other accounts of the same person

Someone whose account is suspended may have registered others. The app writes one `Account registered` line per new account, with its id (`newUserId`) and `requestId`, never the email; nginx logs the same request with the client address and `rid=<requestId>`.

From a reported short code to its account:

```sql
-- the same psql session as in step 1; no row: the link is anonymous
SELECT u.id, u.email, u.created_at, u.suspended_at
FROM urls l JOIN users u ON u.id = l.user_id
WHERE l.short_code = 'CODE' OR l.custom_alias = 'CODE';
```

From that account to its address, and from the address to the others:

```bash
# VM
# 1. the request that registered the account. No output → stop: id not replaced, or the log of this account is gone
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep 'Account registered' \
  | jq -c --arg id 'ACCOUNT_ID' 'select((.newUserId | tostring) == $id) | {time: ."@timestamp", requestId}'

# 2. the first field is the client address
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager | grep 'rid=REQUEST_ID'

# 3. every successful registration from that address
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager \
  | awk -v a='ADDRESS' '$1 == a && /"POST \/api\/auth\/register [^"]*" 201 /' \
  | grep -oE 'rid=[0-9a-f-]{36}' | cut -d= -f2 | sort -u > /tmp/register-rids.txt
wc -l < /tmp/register-rids.txt     # how many; at least 1, the account itself. 0 → stop: check ADDRESS

# 4. the accounts they created
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep 'Account registered' \
  | grep -F -f /tmp/register-rids.txt | jq -r '.newUserId' | sort -nu | paste -sd,     # for example 42,45 → the IDS below
```

- **Compare the whole address**, as above. With `grep '^203.0.113.7'`, an account from `203.0.113.70` would be on the list too.
- **IPv6:** one connection usually has a whole /64, and its address changes. Replace `$1 == a` with `index($1, a) == 1` and give the first four groups with the colon after them: `2001:db8:1:2:`.
- The number of ids in 4 should equal the count in 3. Fewer means some of the app's lines are gone while nginx's are still there: find the missing accounts by time instead. `journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager | grep -F -f /tmp/register-rids.txt` lists every registration; put the time of a missing one in `TIME` (UTC, for example `2026-12-24 17:11:59+00`): `SELECT id, email, created_at FROM users WHERE created_at BETWEEN timestamptz 'TIME' - interval '5 seconds' AND timestamptz 'TIME' + interval '5 seconds';` Several rows mean that more than one person registered in those seconds: look at the links before deciding which.
- The trail goes back about 30 days, or less if the journal filled up first ([Logs](#logs)).

**The same address is not the same person:** a school, an office or a mobile network shares one. Look at every account and its links before suspending anything:

```sql
SELECT u.id, u.email, u.created_at, u.suspended_at, l.short_code, l.is_active, l.original_url
FROM users u LEFT JOIN urls l ON l.user_id = u.id
WHERE u.id = ANY('{IDS}'::bigint[])
ORDER BY u.id, l.id;
```

After an `abuse-signals` email about accounts, start from the accounts instead: those registered in the last 24 hours or creating links in that time, the busiest first.

```sql
SELECT u.id, u.email, u.created_at, count(l.id) AS links_24h
FROM users u LEFT JOIN urls l ON l.user_id = u.id AND l.created_at > now() - interval '24 hours'
WHERE u.created_at > now() - interval '24 hours' OR l.id IS NOT NULL
GROUP BY u.id
ORDER BY links_24h DESC, u.created_at DESC;
```

### Suspend several accounts at once

The two steps above, for a list of ids. `'{IDS}'` becomes, for example, `'{42,45}'`: keep the quotes and the braces. If it is left unreplaced, PostgreSQL stops with `invalid input syntax for type bigint` and nothing changes.

**First add one line per account to the takedown log**, with its **email** and the section name *Disable an account*. Not the ids: after a restore, new accounts can get the ids of accounts that were lost, and a later replay would suspend the wrong person.

```sql
BEGIN;
UPDATE users SET suspended_at = COALESCE(suspended_at, now())
  WHERE id = ANY('{IDS}'::bigint[])
  RETURNING id, email, suspended_at;     -- as many rows as ids → go on; anything else → ROLLBACK
UPDATE refresh_tokens SET revoked_at = now()
  WHERE user_id IN (SELECT id FROM users
                     WHERE id = ANY('{IDS}'::bigint[]) AND suspended_at IS NOT NULL)
    AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now();   -- UPDATE n: their open logins
COMMIT;
```

```bash
# VM, ~/url-shortener; replace IDS inside the SQL
docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -AtX -v ON_ERROR_STOP=1' > /tmp/disable-keys.txt <<'SQL'
WITH d AS (
  UPDATE urls SET is_active = false
   WHERE user_id IN (SELECT id FROM users
                      WHERE id = ANY('{IDS}'::bigint[]) AND suspended_at IS NOT NULL)
  RETURNING short_code, custom_alias
)
SELECT 'url:v2:' || short_code FROM d
UNION ALL
SELECT 'url:v2:' || custom_alias FROM d WHERE custom_alias IS NOT NULL;
SQL
wc -l < /tmp/disable-keys.txt     # cache keys: one per link plus one per alias, for all the accounts
xargs -r docker compose exec -T redis redis-cli DEL < /tmp/disable-keys.txt
curl -s -o /dev/null -w '%{http_code}\n' "https://url.sanzero.me/$(head -1 /tmp/disable-keys.txt | cut -d: -f3)"   # 410
```

This deactivates every link of every account on the list. If one of them may be a stolen account, take it off the list and handle it on its own.

Rehearsed on 2026-12-29 on a throwaway PostgreSQL, with sample log lines in the real format: from an alias to its account, to three accounts from one address (one from `203.0.113.70` and a refused registration were left out), all three suspended with their links and tokens; another account and an anonymous link stayed as they were, and an unreplaced `IDS` changed nothing. Run from start to end the same day on a local stack: short code → account → four accounts from one address (two registered before the log line existed, found by time) → all four suspended; a link still answered `302` until its cache key was deleted, then `410`, and logging in got `403`.

### Lift a suspension

For an account suspended by mistake. If its password leaked, do not lift it: whoever has the password can log in again, and there is no password reset yet (B-47).

**First add a line to the takedown log**, as above, with this section's name. The restore replays the log, so without this line it would suspend the account again.

```bash
# VM
cd ~/url-shortener
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
BEGIN;
UPDATE refresh_tokens SET revoked_at = now()
  WHERE user_id = (SELECT id FROM users
                    WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL)
    AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now();   -- usually 0
UPDATE users SET suspended_at = NULL
  WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL
  RETURNING id, email;     -- exactly one row → COMMIT; anything else → ROLLBACK
COMMIT;
```

- The first `UPDATE` is not a repeat of step 1: a refresh in flight while step 1 ran can commit a new token that step 1 did not see. It was useless while the account was suspended and would work again now. No new token can appear during a suspension, so this one catches it.
- The user logs in again with the same password. An access token from before the suspension also works again if fewer than 15 minutes (`jwt.expiration`) have passed since it was issued.
- **Its links stay deactivated:** the rows do not say whether the owner or step 2 deactivated them.

Rehearsed on the local stack (2026-12-25): after step 1 the access token issued before it, a refresh and a wrong password all got `401`, the right password `403`, while the links still returned `302`; step 2 listed two keys, one of them cached, and that link kept returning `302` until the `DEL`, then `410`. After lifting, the old refresh token still got `401`, logging in returned `200`, and the link stayed `410`. On a throwaway PostgreSQL: the unchanged placeholder and an account that was not suspended changed nothing, a repeated step 1 kept the first time, another user's tokens and links were left alone, and lifting revoked a token added after step 1.

## Delete an account

When someone asks for their account to be deleted. There is no self-service deletion. The `users` row stays, with nothing left in it that says whose it was: deleting it would leave its links redirecting without an owner, indistinguishable from anonymous ones ([Disable an account](#disable-an-account)).

| Data | Afterwards |
|---|---|
| Email, password hash | Replaced with `deleted-<id>` and `!`, which no password matches. The address can register again |
| Links | Deactivated (`410`), destination replaced with `https://deleted.invalid/` |
| Short codes and aliases | Kept, so nobody else can take a name that is already printed somewhere |
| Click records (masked address, User-Agent, time) | Kept: they describe the visitors, and without the account nobody can open the stats |
| nginx log lines | Gone after about 30 days ([Logs](#logs)) |
| Backups | Gone after about 23 days (step 4) |

**First make sure the request comes from the owner.** The sender of an email is easy to forge. Write to the address of the account (a new message, not a reply) and go on only when the answer comes from there. Say that it cannot be undone and that the links stop working.

**Then add a line to the takedown log** in the password manager: the UTC time, the email, the account's id and this section's name. The email is needed until the backups have expired: a restore brings the account back, and the replay ([Restore production](#restore-production), step 6) deletes it again.

**1. Do both steps of [Disable an account](#disable-an-account).** They end the logins, deactivate the links and delete the cache keys, which hold the destinations too.

**2. Replace the personal data.** Links first: once the email is replaced, it no longer finds them. Paste up to `RETURNING id, email;`, read the result, and only then type `COMMIT;`. Pasting everything at once commits before you can look, and an overwritten destination exists only in the backups.

```sql
BEGIN;
UPDATE urls SET original_url = 'https://deleted.invalid/'
  WHERE user_id = (SELECT id FROM users
                    WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL);   -- UPDATE n: all its links
UPDATE users SET email = 'deleted-' || id, password_hash = '!'
  WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL
  RETURNING id, email;     -- exactly one row, with the id from step 1 → COMMIT; anything else → ROLLBACK
```

```sql
COMMIT;
```

If the person also asks for the click records to go, run this in the same transaction, before the two updates:

```sql
DELETE FROM click_events
  WHERE url_id IN (SELECT id FROM urls
                    WHERE user_id = (SELECT id FROM users
                                      WHERE email = lower('EMAIL') AND suspended_at IS NOT NULL));
```

**3. Check.** Replace `ACCOUNT_ID` with the id from step 2:

```sql
SELECT count(*) FROM users WHERE email = lower('EMAIL');     -- 0
SELECT short_code, custom_alias, original_url, is_active FROM urls
  WHERE user_id = 'ACCOUNT_ID';     -- every row: https://deleted.invalid/ and f
```

Then open one of the codes: `410`. Never lift the suspension of a deleted account.

**4. Wait for the backups.** The last backup made before the deletion leaves the repository after about 7 days (7 daily backups kept). Until then, each daily vault copy contains it, and a copy is deleted after 15 days: 7 + 15 = 22 days, plus up to a day for the rule to run. A day without a backup adds a day. Write to the person that the account is deleted and that the data in the backups will be gone **within 30 days** (about 23 in practice; the rest is a margin for failed backups). After that, replace the email in the takedown log with `deleted-<id>` and delete the correspondence.

Rehearsed on a local stack on 2026-12-31: an account with one link that had an alias and was already cached. Afterwards both the code and the alias answered `410`, the old email could not log in (`401`), and a dump of the database contained nothing of the account except the alias. The click-record statement was tested the same day on a throwaway PostgreSQL: only the records of that account were deleted, and an account that was not suspended lost nothing.

## Logs

```bash
docker compose logs nginx --tail 20     # access log: client IP, status, rid=<requestId>, cf_ray=<Cloudflare Ray ID>
docker compose logs app --tail 50       # JSON lines; search by requestId
```

`rid` in the nginx line is the app's `X-Request-ID`, so one request can be followed from Cloudflare (Ray ID) through nginx to the app. `rid=-` means the app never answered.

**`docker compose logs` shows only the container that runs now.** The app and nginx log to the VM's journal (Docker's `journald` driver, B-50), so their lines outlive the container. Read across deploys with:

```bash
# VM
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager       # every app container so far, oldest line first
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager --since '2026-12-30 08:00' --until '2026-12-30 09:00'   # the VM's clock is UTC
```

The other containers keep at most three 10 MB files each, and lose them when they are recreated.

`ops/journald/url-shortener.conf` limits the whole journal of the VM, the system's own lines included:

| Setting | Effect |
|---|---|
| `MaxRetentionSec=30day`, `MaxFileSec=1day` | Lines are deleted after 29 to 30 days. nginx's lines hold the full address of every visitor, which is personal data. Whole files are deleted, by their oldest line: with the default `MaxFileSec` of a month, recent lines would go with the old ones |
| `SystemMaxUse=2G` | When it is full, the oldest file goes first, whoever wrote it. About 60,000 lines a day fit for the full 30 days (about 1.2 KB a line, measured) |
| `RateLimitIntervalSec=0` | No rate limit. All containers share one, as `docker.service`: during a flood on nginx, journald would silently drop the app's lines too |
| `Storage=persistent` | The journal is on disk and survives a reboot |
| `ForwardToSyslog=no` | Ubuntu's default, `yes`, copies every line to `/var/log/syslog`, client addresses included, where neither limit above applies. The system's own lines are now only in the journal too: use `journalctl`, not `/var/log/syslog` or `auth.log` |

Nothing has to be saved before a deploy.

**Refresh token reuse (a login revoked because a used token came back).** nginx logs every failed refresh as the same `401`; the app writes one WARN line only when a used token is presented again and its whole family is revoked — a stolen token or a client that retried. Expired and unknown tokens, a request without the refresh cookie and one without the `X-CSRF-Protection` header log nothing, so a `401` whose `rid` has no app line was one of those four.

```bash
# every revoked login still in the journal
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep 'reuse detected' | jq -c '{time: ."@timestamp", requestId, familyId, familyUserId, userId}'

# from one nginx 401 to the app: copy its rid=…, then
journalctl CONTAINER_NAME=url_shortener_nginx -o cat --no-pager | grep 'POST /api/auth/refresh .* 401 '
journalctl CONTAINER_NAME=url_shortener_app -o cat --no-pager | grep '<rid>'
```

`familyId` identifies the login (`SELECT * FROM refresh_tokens WHERE family_id = '…'`) and `familyUserId` the account it belongs to. `userId` appears only when the request also carried a valid access token, and it is the *caller*: a value different from `familyUserId` means someone replayed another account's token while logged in as themselves. The line never contains the token or its hash. The answer only goes back as far as the journal: an older report cannot be checked.

## Known gaps

- **Production restore rehearsed once:** on 2026-11-30, onto a fresh VM with only the password manager and `main`: RTO 62 minutes. Next rehearsal in 6–12 months, and after any change to this runbook's restore steps.
- **Monitoring blind spots:** Redis is not part of `/readyz`; the origin certificate's expiry is not checked from outside. No metrics or dashboards (B-20).
- **Simple retention:** 7 daily full backups and 14 days of vault copies; nothing older (no weekly or monthly tiers).
- **Manual deploys:** a pull request for `docker-compose.versions.yaml`, then `scp` and `up` by hand (B-15).
- **Single instance:** every deploy and reboot is a short outage; rate limits are in memory (B-02).
- **No screening at creation:** a harmful link works until the next `flagged-links` run finds it, up to 30 minutes, or longer if Google does not list it yet (B-11). Anyone can create a link. Without an account (P5-07) it lives at most 24 hours, within the per-address limit (29 a day) and the site-wide quota (120 in any 24 hours). With an account (open since B-46) it can live forever, at 10 a day per account and about 50 new accounts a day site-wide. A reported link is taken down by hand ([Take down a link](#take-down-a-link)).
- **Logs live on the VM only:** losing the VM loses them (B-51). The app's and nginx's lines are kept for up to 30 days ([Logs](#logs)); the other containers' go with the container.
- **A flood can push the log out:** the journal is limited by size, and nginx also logs the requests it or the app refuses. At about 500 requests a second, 2 GB fills in about an hour (calculated, not measured): the lines that trace an earlier registration or link are then gone. Accepted in B-50.
- **No admin tools:** taking down someone else's link or suspending an account is SQL by hand — [Take down a link](#take-down-a-link), [Disable an account](#disable-an-account).
