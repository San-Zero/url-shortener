#!/usr/bin/env bash
# 已套用的 Flyway migration 不能改、刪、改名：正式站啟動時 checksum 不符，app 起不來（B-33）。
# 用法：scripts/check-migrations.sh [基準 commit]。預設 HEAD^1：在 CI 的 merge commit 上就是合併前的 main
set -euo pipefail
cd "$(dirname "$0")/.."

base=${1:-HEAD^1}
dir=backend/src/main/resources/db/migration/
# 單獨一行：包進 if [ … ] 的話，git diff 失敗（例如 CI 沒抓到基準）會被當成「沒有改動」
changed=$(git diff --diff-filter=MDR --name-status "$base" HEAD -- "$dir")

if [ -n "$changed" ]; then
  {
    echo "FAIL applied migrations were modified, deleted or renamed:"
    echo "$changed"
    echo "Restore them and put the change in a new V* file."
  } >&2
  exit 1
fi

echo "ok   no applied migration changed"
