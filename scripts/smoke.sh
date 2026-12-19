#!/usr/bin/env bash
# README 的 main flow，逐步斷言狀態碼（P4.5-05）。用法：scripts/smoke.sh [base URL]
set -euo pipefail

BASE=${1:-http://127.0.0.1}
body=$(mktemp)
jar=$(mktemp)   # curl 的 cookie 檔：login 寫入 refresh cookie，之後的 refresh／logout 從這裡送出
trap 'rm -f "$body" "$jar"' EXIT
CSRF='X-CSRF-Protection: 1'   # login／refresh／logout 沒帶它就是 401（SecurityConfig）
COOKIE=__Host-refresh_token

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
expect 200 "login" -X POST "$BASE/api/auth/login" -c "$jar" -H "$CSRF" \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}"

# 2. Trade the refresh cookie for a new access token and a new cookie; the steps below use both
expect 200 "refresh" -X POST "$BASE/api/auth/refresh" -b "$jar" -c "$jar" -H "$CSRF"
TOKEN=$(jq -r .accessToken "$body")
# 第 6 步要在 logout 清掉 cookie 檔之後再送一次這個 token。curl 的 cookie 檔以 tab 分欄：第 6 欄名字、第 7 欄值
REFRESH=$(awk -v name="$COOKIE" '$6 == name { print $7 }' "$jar")
[ -n "$REFRESH" ] || { echo "FAIL refresh: no $COOKIE cookie in the response" >&2; exit 1; }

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

# 6. Log out (204, also clears the cookie); the same refresh token is then rejected (401)
expect 204 "logout" -X POST "$BASE/api/auth/logout" -b "$jar" -c "$jar" -H "$CSRF"
# 明送剛登出的那個 token，不用 cookie 檔：logout 已把檔裡的 cookie 清掉，沒帶 cookie 本來就是 401，證明不了伺服器撤銷了它
expect 401 "refresh after logout" -X POST "$BASE/api/auth/refresh" \
  -b "$COOKIE=$REFRESH" -H "$CSRF"

# 7. The frontend: nginx hands url-app.sanzero.me to the frontend container
expect 200 "frontend page" "$BASE/login" -H "Host: url-app.sanzero.me"
grep -q 'id="root"' "$body" || { echo "FAIL frontend page: not the frontend's index.html" >&2; exit 1; }
expect 404 "frontend missing asset" "$BASE/assets/missing.js" -H "Host: url-app.sanzero.me"
