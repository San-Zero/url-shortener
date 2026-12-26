#!/usr/bin/env bash
# README 的 main flow，逐步斷言狀態碼（P4.5-05）。用法：scripts/smoke.sh [base URL]
set -euo pipefail

BASE=${1:-http://127.0.0.1}
body=$(mktemp)
jar=$(mktemp)   # curl 的 cookie 檔：login 寫入 refresh cookie，之後的 refresh／logout 從這裡送出
headers=$(mktemp)   # curl -D 寫入的回應 header（第 8 段檢查前端的安全 header）
trap 'rm -f "$body" "$jar" "$headers"' EXIT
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
# 每個 IP 只能註冊 5 次，之後每 4 小時補 1 次：連跑第 6 次會在這裡拿到 429。
# docker compose restart app 會清空（限流只存在記憶體）；全站 24 小時 50 個帳號從資料庫數，重啟不會重置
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

# 7. Create a link anonymously (no Authorization header), then follow it
# 開關（APP_ANONYMOUS_LINKS_ENABLED）關著是 401
expect 201 "anonymous create" -X POST "$BASE/api/urls" \
  -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/anonymous"}'
CODE=$(jq -r .shortCode "$body")
expect 302 "anonymous redirect" "$BASE/$CODE"

# 8. The frontend: nginx hands url-app.sanzero.me to the frontend container
# 安全 header 寫在 frontend/nginx.conf：CSP 改了，這裡要一起改
CSP="default-src 'self'; style-src 'self' 'unsafe-inline'; connect-src https://url.sanzero.me; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"

# expect_security_headers <名稱>：檢查 $headers 裡的三個安全 header，少一個或 CSP 不同就以 1 結束
expect_security_headers() {
  local name=$1 want
  for want in "content-security-policy: $CSP" "x-content-type-options: nosniff" \
    "strict-transport-security: max-age=31536000"; do
    # curl 寫的每一行以 \r\n 結尾：先拿掉 \r，-x 才能比對整行；-i 不分大小寫，-F 不把 CSP 當成正規表示式
    if ! tr -d '\r' < "$headers" | grep -qixF -- "$want"; then
      echo "FAIL $name: missing header '$want'" >&2
      cat "$headers" >&2
      exit 1
    fi
  done
  echo "ok   $name security headers"
}

expect 200 "frontend page" "$BASE/login" -H "Host: url-app.sanzero.me" -D "$headers"
grep -q 'id="root"' "$body" || { echo "FAIL frontend page: not the frontend's index.html" >&2; exit 1; }
expect_security_headers "frontend page"
# 404 也要帶：nginx.conf 的 add_header 沒有 always 的話，只有 2xx、3xx 會帶
expect 404 "frontend missing asset" "$BASE/assets/missing.js" -H "Host: url-app.sanzero.me" -D "$headers"
expect_security_headers "frontend missing asset"

# 9. Where to report: security.txt on both hosts (front nginx serves docker/nginx/static), and the
#    short-link host's root sends people to the frontend, whose footer lists the addresses
# expect_header <名稱> <整行 header>：$headers 裡沒有這一行（不分大小寫）就以 1 結束
expect_header() {
  local name=$1 want=$2
  if ! tr -d '\r' < "$headers" | grep -qixF -- "$want"; then
    echo "FAIL $name: missing header '$want'" >&2
    cat "$headers" >&2
    exit 1
  fi
}

expect 200 "security.txt" "$BASE/.well-known/security.txt" -D "$headers"
grep -q '^Contact: mailto:security@sanzero.me' "$body" || { echo "FAIL security.txt: no Contact line" >&2; exit 1; }
expect_header "security.txt" "content-type: text/plain; charset=utf-8"
# url-app 少了自己的 location 時，前端會回 200 的 index.html：只看狀態碼抓不到，要看內容
expect 200 "frontend security.txt" "$BASE/.well-known/security.txt" -H "Host: url-app.sanzero.me" -D "$headers"
grep -q '^Contact: mailto:security@sanzero.me' "$body" || { echo "FAIL frontend security.txt: not security.txt" >&2; exit 1; }
expect_header "frontend security.txt" "content-type: text/plain; charset=utf-8"
expect 302 "short-link root" "$BASE/" -D "$headers"
expect_header "short-link root" "location: https://url-app.sanzero.me/"

# 10. What a person sees when a short link does not work: nginx swaps the JSON for a page, for browsers only (B-31)
# 狀態碼都是 410，只看它分不出拿到的是網頁還是 JSON，所以要看內容和 header。$ALIAS 在第 5 段已經停用
expect 410 "browser error page" "$BASE/$ALIAS" -H 'Accept: text/html' -D "$headers"
grep -q 'This short link no longer works' "$body" || { echo "FAIL browser error page: not 410.html" >&2; exit 1; }
# error_page 會丟掉 app 的 header，no-store 是 nginx 補回來的：少了它，瀏覽器可以把錯誤頁存起來重用
expect_header "browser error page" "cache-control: no-store"
# curl 預設送 Accept: */*，和 API client 一樣要拿到原本的 problem detail
expect 410 "api error body" "$BASE/$ALIAS" -D "$headers"
expect_header "api error body" "content-type: application/problem+json"
expect 404 "favicon" "$BASE/favicon.ico"
