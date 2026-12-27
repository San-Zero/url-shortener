#!/usr/bin/env bash
# 每 30 分鐘由 url-shortener-health.timer 執行，結果回報 Healthchecks.io 的兩個 check：
#   vm-health：WAL 封存、磁碟；abuse-signals：匿名連結、新帳號、帳號連結的數量，Google Safe Browsing 的標記。
# 分成兩個 check：Healthchecks.io 只在變成 Down 的那一刻寄信，共用一個的話，濫用告警（會紅將近 24 小時）會蓋掉封存告警。
# 正常 → ping；有問題 → /fail，問題寫在 body（會出現在告警 email）；VM 掛了 → 沒有 ping → 兩個都逾時告警。
set -euo pipefail

: "${HC_VM_HEALTH_URL:?HC_VM_HEALTH_URL is not set}"
: "${HC_ABUSE_SIGNALS_URL:?HC_ABUSE_SIGNALS_URL is not set}"
: "${SAFE_BROWSING_API_KEY:?SAFE_BROWSING_API_KEY is not set}"   # /etc/url-shortener/safe-browsing.env

cd "$(dirname "$0")/../.."

disk_limit=${DISK_ALERT_PERCENT:-80}
# 30：超過單一位址一天的上限（rate-limit.anonymous-create，29），一定有兩個以上的來源
anon_limit=${ANON_ALERT_COUNT:-30}
# 12：超過單一位址一天能註冊的上限（rate-limit.register，11），一定有兩個以上的來源
account_limit=${ACCOUNT_ALERT_COUNT:-12}
# 40：每個帳號一天最多 10 條（account-limits.links-per-day），至少有 4 個帳號在建
account_link_limit=${ACCOUNT_LINK_ALERT_COUNT:-40}
problems=()   # → vm-health
abuse=()      # → abuse-signals

# ① 封存：最近一次失敗比最近一次成功還新 → 正在失敗（token 過期、R2 故障…）。
#    不看「多久沒封存」：資料庫閒置時本來就可能很久不切 WAL。
#    只看磁碟不夠：queue-max（4GiB）會先開始丟 WAL，磁碟永遠不會滿。
if ! failing=$(echo "select coalesce(last_failed_time > coalesce(last_archived_time, '-infinity'), false) from pg_stat_archiver;" \
      | docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  problems+=("cannot query PostgreSQL")
elif [ "$failing" = "t" ]; then
  problems+=("WAL archiving is failing (pg_stat_archiver)")
fi

# ③ 磁碟：封存以外的原因（舊 image 累積、log 變大）
used=$(df --output=pcent / | tail -n 1 | tr -dc '0-9')
if [ "$used" -ge "$disk_limit" ]; then
  problems+=("disk / is ${used}% full (limit ${disk_limit}%)")
fi

# ④ 匿名連結：過去 24 小時建立的數量，從資料庫算——app 的 WARN 只寫第 1 次和每 1000 次，重建容器就沒了。
#    停用、過期的也算：量的是建立的速度；只數還活著的，下架越多數字越小，看起來像攻擊停了。
#    user_id IS NULL 目前等於匿名（還沒有刪帳號的功能）。created_at 沒有 index：表大到查詢變慢時再加
if ! anon=$(echo "select count(*) from urls where user_id is null and created_at > now() - interval '24 hours';" \
      | docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  abuse+=("cannot query PostgreSQL")
elif [ "$anon" -ge "$anon_limit" ]; then
  abuse+=("${anon} anonymous links created in the last 24 hours (limit ${anon_limit})")
fi

# ⑤ 新帳號：過去 24 小時註冊成功的數量。單一位址開的帳號到不了門檻，那種靠 ⑥
if ! accounts=$(echo "select count(*) from users where created_at > now() - interval '24 hours';" \
      | docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  abuse+=("cannot count new accounts")
elif [ "$accounts" -ge "$account_limit" ]; then
  abuse+=("${accounts} accounts registered in the last 24 hours (limit ${account_limit})")
fi

# ⑥ 帳號建立的連結：所有帳號加起來，停用、過期的也算（理由同 ④）
if ! account_links=$(echo "select count(*) from urls where user_id is not null and created_at > now() - interval '24 hours';" \
      | docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  abuse+=("cannot count links created by accounts")
elif [ "$account_links" -ge "$account_link_limit" ]; then
  abuse+=("${account_links} links created by accounts in the last 24 hours (limit ${account_link_limit})")
fi

# ⑦ Safe Browsing：Search Console 不保證被標記時寄信，所以每次自己問 Google（Lookup API v4，限非商業用途）。
#    只查根網址：抓得到整個網域被標記；單一路徑被標記要查那條路徑才比對得到，那種靠 abuse@ 的檢舉。
#    查不到也是問題：略過的話，key 被撤銷或 API 被停用時這項檢查會永遠沒聲音。
#    SAFE_BROWSING_CHECK_URLS 給測試用（例：https://testsafebrowsing.appspot.com/s/phishing.html 一定被標記）
read -ra sb_urls <<< "${SAFE_BROWSING_CHECK_URLS:-https://url.sanzero.me/ https://url-app.sanzero.me/}"
sb_request=$(jq -n '{
  client: {clientId: "url-shortener-vm-health", clientVersion: "1"},
  threatInfo: {
    threatTypes: ["MALWARE", "SOCIAL_ENGINEERING", "UNWANTED_SOFTWARE"],
    platformTypes: ["ANY_PLATFORM"],
    threatEntryTypes: ["URL"],
    threatEntries: [$ARGS.positional[] | {url: .}]
  }
}' --args "${sb_urls[@]}")
if ! sb_response=$(curl -fsS -m 10 --retry 3 -H 'Content-Type: application/json' --data-binary "$sb_request" \
      "https://safebrowsing.googleapis.com/v4/threatMatches:find?key=$SAFE_BROWSING_API_KEY"); then
  abuse+=("cannot query Safe Browsing")
elif ! sb_flagged=$(jq -r '.matches[]? | "\(.threat.url) (\(.threatType))"' <<< "$sb_response"); then
  abuse+=("cannot read the Safe Browsing response")
elif [ -n "$sb_flagged" ]; then
  while IFS= read -r line; do
    abuse+=("flagged by Safe Browsing: $line")
  done <<< "$sb_flagged"
fi

# report <ping URL> [問題...]：沒有問題 → ping；有 → /fail，每個問題一行
report() {
  local url=$1
  shift
  if [ "$#" -eq 0 ]; then
    curl -fsS -m 10 --retry 3 -o /dev/null "$url"
  else
    printf '%s\n' "$@" | curl -fsS -m 10 --retry 3 -o /dev/null --data-binary @- "$url/fail"
  fi
}

report "$HC_VM_HEALTH_URL" "${problems[@]}"
report "$HC_ABUSE_SIGNALS_URL" "${abuse[@]}"
