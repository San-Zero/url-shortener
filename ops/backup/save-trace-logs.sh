#!/usr/bin/env bash
# 重建 app 或 nginx 之前手動執行：容器重建時 log 會一起刪掉，先把追查濫用要用的行存下來。
# 只存成功建立帳號、連結的行。檔案裡有完整的 client IP（個資）：只有自己讀得到，每次執行時刪掉過期的。
# B-50 讓 log 不隨容器消失之後，這個腳本就可以刪掉。
set -euo pipefail
umask 077

cd "$(dirname "$0")/../.."

dir=${TRACE_LOG_DIR:-$HOME/trace-logs}
keep_days=${TRACE_LOG_KEEP_DAYS:-30}
stamp=$(date -u +%Y%m%dT%H%M%SZ)
mkdir -p "$dir"

# save <服務> <grep 樣式> <檔案>。grep 的 1 是「沒有符合的行」，不算失敗；2 以上才是
save() {
  docker compose logs "$1" --no-log-prefix | { grep -E "$2" || [ "$?" -eq 1 ]; } > "$3"
  echo "$1: $(wc -l < "$3") lines → $3"
}

save app '"message":"(Account registered|Anonymous link created)"' "$dir/app-$stamp.jsonl"
save nginx '"POST /api/(auth/register|urls) [^"]*" 201 ' "$dir/nginx-$stamp.log"

# 存檔成功才會走到這裡。-mtime +N 是「超過 N+1 天」，所以減 1
find "$dir" -maxdepth 1 -type f \( -name 'app-*.jsonl' -o -name 'nginx-*.log' \) -mtime "+$((keep_days - 1))" -delete
echo "saved"
