# Deployment runbook

**English** | [繁體中文](deploy.zh-TW.md)

How the live service at **<https://url.sanzero.me>** is built, deployed and operated. Decisions and their reasoning are in the learning note [`docs/learning/P4-06-cloud-vm-deployment.md`](learning/P4-06-cloud-vm-deployment.md).

## Topology

```mermaid
flowchart LR
    user(["Browser / curl"])
    cf["Cloudflare edge<br/>TLS for browsers · DDoS protection<br/>Always Use HTTPS (301)"]
    user -- "HTTPS" --> cf

    subgraph aws["AWS ap-southeast-2 · EC2 t4g.small (ARM, 2 GB) · Elastic IP 15.134.22.31"]
        sg{{"Security group<br/>443 ← Cloudflare prefix list<br/>22 ← admin IP only"}}
        nginx["nginx<br/>TLS with Cloudflare Origin CA<br/>realip · sets X-Forwarded-For/Proto"]
        app["Spring Boot app<br/>image pinned by IMAGE_TAG"]
        pg[("PostgreSQL 16")]
        redis[("Redis 7")]
        sg --> nginx -- "HTTP :8080" --> app
        app --> pg
        app --> redis
    end

    cf -- "HTTPS :443<br/>Full (strict)" --> sg

    gha["GitHub Actions<br/>ubuntu-24.04-arm"]
    ghcr[("GHCR<br/>ghcr.io/san-zero/url-shortener")]
    gha -- "push sha-&lt;short sha&gt;, latest" --> ghcr
    ghcr -. "docker pull" .-> app
```

| Layer | What it does | Where it is configured |
|---|---|---|
| Cloudflare | DNS `url` → A `15.134.22.31`, proxied (orange cloud); SSL/TLS mode **Full (strict)** (zone-wide); Always Use HTTPS | Cloudflare dashboard, zone `sanzero.me` |
| Security group | Inbound 443 only from prefix list `cloudflare-ipv4` (`pl-051a9337dff8b52a4`, 15 of max 20 entries); 22 only from the admin's IP | AWS console → EC2 → Security Groups |
| nginx | Terminates TLS (Origin CA certificate for `url.sanzero.me`, valid to 2041); trusts `CF-Connecting-IP` only from Cloudflare ranges; overwrites `X-Forwarded-For` and `X-Forwarded-Proto` | `nginx/default.conf`, `nginx/cloudflare-realip.conf`, `nginx/tls.conf` |
| app | Trusts `X-Forwarded-*` only from private-network peers (`server.forward-headers-strategy: native`); publishes no port | `application.yaml` (baked into the image) |
| Compose | Production override: GHCR image by tag, no build, no published PostgreSQL/Redis ports, 443 published, log rotation | `docker-compose.yaml` + `docker-compose.prod.yaml` |

## The VM

- **Instance:** `i-0d491974fed9c3c9f` (`url-shortener`), Ubuntu 24.04 LTS (arm64), 20 GiB gp3, CPU credits **Standard** (no surplus charges), IMDSv2 required, no IAM role.
- **Account:** the "AWS (new)" experience — the Region (Sydney) is assigned from the contact country and cannot be changed without activating advanced features, which is irreversible. Free plan.
- **SSH:** `ssh -i ~/.ssh/url-shortener-aws ubuntu@15.134.22.31`. If it suddenly times out, the admin's home IP has probably changed — update the port 22 rule.
- **Files on the VM** (`~/url-shortener/`, copied with `scp`, not a git checkout):

```
~/url-shortener/
├── docker-compose.yaml
├── docker-compose.prod.yaml
├── .env                     # VM only, -rw-------; never copied from a laptop
└── nginx/
    ├── default.conf
    ├── cloudflare-realip.conf
    ├── tls.conf
    └── certs/               # VM only, drwx------: origin.pem, origin.key
```

`.env` on the VM:

| Variable | Meaning |
|---|---|
| `COMPOSE_FILE=docker-compose.yaml:docker-compose.prod.yaml` | Plain `docker compose …` reads both files |
| `IMAGE_TAG=sha-…` | The deployed commit. Compose refuses to start without it |
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Generated on the VM (`openssl rand -base64 24`) |
| `JWT_SECRET` | Generated on the VM (`openssl rand -base64 32`); different from every other environment, so tokens never cross environments |

## Deploy a new version

1. Merge the change into `main`. CI runs `test`, then `image` builds on an ARM runner and pushes `ghcr.io/san-zero/url-shortener:sha-<first 7 chars of the merge commit>` and `latest`.
2. Check that the `image` job is green and note the tag.
3. On the VM:

```bash
cd ~/url-shortener
sed -i 's/^IMAGE_TAG=.*/IMAGE_TAG=sha-NEWSHA/' .env     # always a sha tag, never latest
docker compose pull app
docker compose up -d --wait                            # recreates the app only (~20-30 s of downtime)
```

4. Verify from outside — a real redirect, not just health (a wrong Redis host still reports healthy):

```bash
curl -sS https://url.sanzero.me/readyz                 # {"status":"UP"}
curl -sI https://url.sanzero.me/hello | head -1        # HTTP/2 302
```

There is a short outage on every deploy: one app instance, recreated in place.

## Roll back

Put the previous sha back into `IMAGE_TAG` and run step 3 again. The old image is still on GHCR (and usually still on the VM). A rollback cannot undo a Flyway migration that already ran — migrations are append-only, so a release with a schema change needs a forward fix instead.

## Change nginx or compose files

These files are not in the image. After changing them in the repo:

```bash
# laptop, repo root
scp -i ~/.ssh/url-shortener-aws docker-compose.yaml docker-compose.prod.yaml ubuntu@15.134.22.31:~/url-shortener/
scp -i ~/.ssh/url-shortener-aws nginx/*.conf ubuntu@15.134.22.31:~/url-shortener/nginx/
```

```bash
# VM
cd ~/url-shortener
docker compose run --rm --no-deps nginx nginx -t   # checks the new files in a throwaway container before touching the live one
docker compose up -d --force-recreate nginx
```

Check with `run`, not `exec`: the running container may still see the old file. Recreate rather than `restart` or `nginx -s reload`: a single-file bind mount keeps pointing at the old file once an editor or copy tool replaces it.

## Cloudflare IP ranges (two copies)

Cloudflare's ranges live in two places that must change together:

1. `nginx/cloudflare-realip.conf` — whom nginx believes about the client IP. Regenerate with the command in its header.
2. The AWS prefix list `cloudflare-ipv4` — who may connect to 443. In CloudShell (Sydney):

```bash
aws ec2 get-managed-prefix-list-entries --prefix-list-id pl-051a9337dff8b52a4 --query 'Entries[].Cidr'
# add or remove with: aws ec2 modify-managed-prefix-list --prefix-list-id … --current-version N --add-entries Cidr=… / --remove-entries Cidr=…
```

A missing range does not open a hole: requests through it are either refused by the security group or attributed to Cloudflare's IP (shared rate-limit bucket). IPv6 ranges are not in the prefix list because the VM has no IPv6 address.

## Expiry dates

| Item | Expires | When it lapses |
|---|---|---|
| GHCR pull token (classic PAT, `read:packages` only) | about 2027-05-07 | `docker compose pull` fails; running containers keep running. Create a new token and `docker login ghcr.io` again |
| Cloudflare Origin CA certificate | 2041-11-03 | Cloudflare returns 526. Revoke and reissue in SSL/TLS → Origin Server if the key leaks |
| AWS Free plan | about 6 months after sign-up, or when the credits run out | The account closes unless upgraded to the Paid plan |

## Logs

```bash
docker compose logs nginx --tail 20     # access log: client IP, status, rid=<requestId>, cf_ray=<Cloudflare Ray ID>
docker compose logs app --tail 50       # JSON lines; search by requestId
```

`rid` in the nginx line is the app's `X-Request-ID`, so one request can be followed from Cloudflare (Ray ID) through nginx to the app. `rid=-` means the app never answered. Every container keeps at most three 10 MB log files.

## Known gaps

- **No backups:** PostgreSQL lives in a Docker volume on the instance's disk. Losing the volume loses the data (B-16).
- **No monitoring or alerting:** nobody is told when the site is down (B-16).
- **Manual deploys:** tag edit and `scp` by hand (B-15).
- **Single instance:** every deploy and reboot is a short outage; rate limits are in memory (B-02).
- **Open registration:** anyone can sign up and create redirects on `url.sanzero.me`, and destinations are not screened (B-11, B-17).
