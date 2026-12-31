#!/usr/bin/env bash
# 每 30 分鐘由 url-shortener-health.timer 執行，結果回報 Healthchecks.io 的三個 check：
#   vm-health：WAL 封存、磁碟；abuse-signals：匿名連結、新帳號、帳號連結的數量；
#   flagged-links：根網址或連結的目的地被 Google Safe Browsing 標記。
# 分開的原因：Healthchecks.io 只在變成 Down 的那一刻寄信。共用一個的話，數量告警（會紅將近 24 小時）會蓋掉封存告警和標記告警。
# 正常 → ping；有問題 → /fail，問題寫在 body（會出現在告警 email）；VM 掛了 → 沒有 ping → 三個都逾時告警。
set -euo pipefail

: "${HC_VM_HEALTH_URL:?HC_VM_HEALTH_URL is not set}"
: "${HC_ABUSE_SIGNALS_URL:?HC_ABUSE_SIGNALS_URL is not set}"
: "${HC_FLAGGED_LINKS_URL:?HC_FLAGGED_LINKS_URL is not set}"
: "${SAFE_BROWSING_API_KEY:?SAFE_BROWSING_API_KEY is not set}"   # /etc/url-shortener/safe-browsing.env

cd "$(dirname "$0")/../.."

disk_limit=${DISK_ALERT_PERCENT:-80}
# 30：超過單一位址一天的上限（rate-limit.anonymous-create，29），一定有兩個以上的來源
anon_limit=${ANON_ALERT_COUNT:-30}
# 12：超過單一位址一天能註冊的上限（rate-limit.register，11），一定有兩個以上的來源
account_limit=${ACCOUNT_ALERT_COUNT:-12}
# 40：每個帳號一天最多 10 條（account-limits.links-per-day），至少有 4 個帳號在建
account_link_limit=${ACCOUNT_LINK_ALERT_COUNT:-40}
# 只查最近幾天建立的連結：全部都查的話，請求數會跟著連結總數一直增加
link_days=${LINK_CHECK_DAYS:-7}
problems=()   # → vm-health
abuse=()      # → abuse-signals
flagged=()    # → flagged-links

# ① 封存：最近一次失敗比最近一次成功還新 → 正在失敗（token 過期、R2 故障…）。
#    不看「多久沒封存」：資料庫閒置時本來就可能很久不切 WAL。
#    只看磁碟不夠：queue-max（4GiB）會先開始丟 WAL，磁碟永遠不會滿。
if ! failing=$(echo "select coalesce(last_failed_time > coalesce(last_archived_time, '-infinity'), false) from pg_stat_archiver;" \
      | docker compose exec -T postgres sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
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
#    user_id IS NULL 等於匿名：刪除帳號時保留 users 那一列（docs/deploy.md 的 Delete an account）。created_at 沒有 index：表大到查詢變慢時再加
if ! anon=$(echo "select count(*) from urls where user_id is null and created_at > now() - interval '24 hours';" \
      | docker compose exec -T postgres sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  abuse+=("cannot query PostgreSQL")
elif [ "$anon" -ge "$anon_limit" ]; then
  abuse+=("${anon} anonymous links created in the last 24 hours (limit ${anon_limit})")
fi

# ⑤ 新帳號：過去 24 小時註冊成功的數量。單一位址開的帳號到不了門檻，那種靠 ⑥
if ! accounts=$(echo "select count(*) from users where created_at > now() - interval '24 hours';" \
      | docker compose exec -T postgres sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  abuse+=("cannot count new accounts")
elif [ "$accounts" -ge "$account_limit" ]; then
  abuse+=("${accounts} accounts registered in the last 24 hours (limit ${account_limit})")
fi

# ⑥ 帳號建立的連結：所有帳號加起來，停用、過期的也算（理由同 ④）
if ! account_links=$(echo "select count(*) from urls where user_id is not null and created_at > now() - interval '24 hours';" \
      | docker compose exec -T postgres sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  abuse+=("cannot count links created by accounts")
elif [ "$account_links" -ge "$account_link_limit" ]; then
  abuse+=("${account_links} links created by accounts in the last 24 hours (limit ${account_link_limit})")
fi

# ⑦ 要檢查目的地的連結：還活著、最近建立的，帳號和匿名都查。用 JSON 拿，網址裡的引號和分隔符號由 PostgreSQL 處理
if ! links=$(echo "select coalesce(json_agg(json_build_object('code', short_code, 'url', original_url)), '[]')
        from urls
        where is_active
          and (expires_at is null or expires_at > now())
          and created_at > now() - interval '${link_days} days';" \
      | docker compose exec -T postgres sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At'); then
  flagged+=("cannot list links to check")
  links='[]'   # 失敗已經記下；空清單讓 ⑧ 仍然能檢查根網址
fi

# 根網址和連結一起切批：Lookup API 一個請求最多 500 個網址
read -ra sb_urls <<< "${SAFE_BROWSING_CHECK_URLS:-https://url.sanzero.me/ https://url-app.sanzero.me/}"
if ! batches=$(jq -c '$ARGS.positional + [.[].url] | unique | range(0; length; 500) as $i | .[$i:$i+500]' \
      --args "${sb_urls[@]}" <<< "$links"); then
  flagged+=("cannot batch links to check")
  batches=''
fi

# ⑧ Safe Browsing：Search Console 不保證被標記時寄信，所以每次自己問 Google（Lookup API v4，限非商業用途）。
#    根網址抓得到整個網域被標記；連結的目的地抓得到有人拿短網址指向惡意網站。
#    查不到也是問題：略過的話，key 被撤銷或 API 被停用時這項檢查會永遠沒聲音。
#    信裡只放短碼，不放目的地：不把釣魚網址寄給自己，信也比較不會被擋。
#    SAFE_BROWSING_CHECK_URLS 給測試用（例：https://testsafebrowsing.appspot.com/s/phishing.html 一定被標記）
while IFS= read -r batch; do
  if [ -z "$batch" ]; then
    continue   # 切批失敗時 batches 是空的，<<< 仍然會給一個空行
  fi

  # 請求走標準輸入（@-）：500 個網址可能超過命令列參數的長度上限
  if ! response=$(jq '{
          client: {clientId: "url-shortener-vm-health", clientVersion: "1"},
          threatInfo: {
            threatTypes: ["MALWARE", "SOCIAL_ENGINEERING", "UNWANTED_SOFTWARE"],
            platformTypes: ["ANY_PLATFORM"],
            threatEntryTypes: ["URL"],
            threatEntries: [.[] | {url: .}]
          }
        }' <<< "$batch" \
        | curl -fsS -m 10 --retry 3 -H 'Content-Type: application/json' --data-binary @- \
          "https://safebrowsing.googleapis.com/v4/threatMatches:find?key=$SAFE_BROWSING_API_KEY"); then
    flagged+=("cannot query Safe Browsing")
    break      # 下一批多半也會失敗，不要每一批都等到逾時
  fi

  # -s 把 links 和回應讀成 [links, 回應]，再把被標記的網址換成短碼（同一個網址可能有好幾個）。
  # 沒有標記時 Google 回 {}；回應是空的就不是答案，要當成失敗
  if ! matches=$(jq -rs '
          if length != 2 then error("empty response") else . end
          | .[0] as $links
          | .[1].matches[]?
          | .threat.url as $url
          | [($ARGS.positional[] | select(. == $url)), ($links[] | select(.url == $url) | .code)] as $names
          | "\(if $names == [] then "unknown link" else $names | join(", ") end) (\(.threatType))"
        ' --args "${sb_urls[@]}" <<< "$links$response"); then
    flagged+=("cannot read the Safe Browsing response")
    break
  fi

  while IFS= read -r line; do
    if [ -n "$line" ]; then
      flagged+=("flagged by Safe Browsing: $line")
    fi
  done <<< "$matches"
done <<< "$batches"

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
report "$HC_FLAGGED_LINKS_URL" "${flagged[@]}"
