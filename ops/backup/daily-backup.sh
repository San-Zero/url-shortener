#!/usr/bin/env bash
set -euo pipefail

: "${HC_DAILY_BACKUP_URL:?HC_DAILY_BACKUP_URL is not set}"
trap 'curl -fsS -m 10 --retry 3 -o /dev/null "$HC_DAILY_BACKUP_URL/fail"' ERR
curl -fsS -m 10 --retry 3 -o /dev/null "$HC_DAILY_BACKUP_URL/start" || true

cd "$(dirname "$0")/../.."

for _ in $(seq 30); do
  docker compose exec -T postgres pg_isready -q && break
  sleep 10
done

snap=$(date -u +%Y%m%dT%H%M%SZ)

docker compose exec -T -u postgres postgres pgbackrest backup --type=full
docker compose run --rm -T vault-copy copy source: "target:$snap"   # bucket names: alias remotes in docker-compose.prod.yaml

echo "vault snapshot: $snap"

curl -fsS -m 10 --retry 3 -o /dev/null "$HC_DAILY_BACKUP_URL"
