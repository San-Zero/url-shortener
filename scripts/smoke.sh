#!/usr/bin/env bash
# README 的 main flow，逐步斷言狀態碼（P4.5-05）。用法：scripts/smoke.sh [base URL]
set -euo pipefail

BASE=${1:-http://127.0.0.1}
body=$(mktemp)
trap 'rm -f "$body"' EXIT

# expect <狀態碼> <名稱> <curl 參數...>：不符就印出回應 body，以 1 結束
expect() {
  local want=$1 name=$2
  shift 2
  local got   # 分兩行：local got=$(…) 會把 curl 的失敗吃掉，set -e 就停不下來
  got=$(curl -sS -m 10 -o "$body" -w '%{http_code}' "$@")
  if [ "$got" != "$want" ]; then
    echo "FAIL $name: expected $want, got $got" >&2
    cat "$body" >&2
    echo >&2
    exit 1
  fi
  echo "ok   $name $got"
}

RUN="$(date +%s)-$RANDOM"   # 秒數＋隨機數：同一秒內連跑兩次也不會撞名
EMAIL="smoke-$RUN@example.com"
PASSWORD=correct-horse-battery

# 1. Register, then log in
expect 201 "register" -X POST "$BASE/api/auth/register" \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}"
expect 200 "login" -X POST "$BASE/api/auth/login" \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}"
REFRESH=$(jq -r .refreshToken "$body")

# 2. Trade the refresh token for a new pair; the steps below use the new access token
expect 200 "refresh" -X POST "$BASE/api/auth/refresh" \
  -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH\"}"
TOKEN=$(jq -r .accessToken "$body")
REFRESH=$(jq -r .refreshToken "$body")

ALIAS="smoke-$RUN" # 整串不等於任何保留字；每次都不同，因為軟刪除不釋放 alias

# 3. Create a link with an alias
expect 201 "create" -X POST "$BASE/api/urls" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"originalUrl\":\"https://example.com/docs\",\"customAlias\":\"$ALIAS\"}"

# 4. Follow it (302), then read its stats
expect 302 "redirect" "$BASE/$ALIAS"
expect 200 "stats" "$BASE/api/urls/$ALIAS/stats" -H "Authorization: Bearer $TOKEN"

# 5. Deactivate it (204); the redirect now returns 410
expect 204 "deactivate" -X DELETE "$BASE/api/urls/$ALIAS" -H "Authorization: Bearer $TOKEN"
expect 410 "redirect after deactivate" "$BASE/$ALIAS"

# 6. Log out (204); the same refresh token is then rejected (401)
expect 204 "logout" -X POST "$BASE/api/auth/logout" \
  -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH\"}"
expect 401 "refresh after logout" -X POST "$BASE/api/auth/refresh" \
  -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH\"}"
