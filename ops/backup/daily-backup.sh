#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/../.."

for _ in $(seq 30); do
  docker compose exec -T postgres pg_isready -q && break
  sleep 10
done

snap=$(date -u +%Y%m%dT%H%M%SZ)

docker compose exec -T -u postgres postgres pgbackrest backup --type=full
docker compose run --rm -T vault-copy copy repo:url-shortener-backup/repo "vault:url-shortener-vault/$snap"

echo "vault snapshot: $snap"

# Step 5：在這裡向外部服務報到
