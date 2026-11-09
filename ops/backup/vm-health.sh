#!/usr/bin/env bash
# 每 30 分鐘由 url-shortener-health.timer 執行：檢查 WAL 封存與磁碟，結果回報 Healthchecks.io（vm-health）。
# 正常 → ping；有問題 → /fail，問題寫在 body（會出現在告警 email）；VM 掛了 → 沒有 ping → 逾時告警。
set -euo pipefail

: "${HC_VM_HEALTH_URL:?HC_VM_HEALTH_URL is not set}"

cd "$(dirname "$0")/../.."

disk_limit=${DISK_ALERT_PERCENT:-80}
problems=()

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

if [ "${#problems[@]}" -eq 0 ]; then
  curl -fsS -m 10 --retry 3 -o /dev/null "$HC_VM_HEALTH_URL"
else
  printf '%s\n' "${problems[@]}" \
    | curl -fsS -m 10 --retry 3 -o /dev/null --data-binary @- "$HC_VM_HEALTH_URL/fail"
fi
