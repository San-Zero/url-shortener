#!/usr/bin/env bash
# 中英兩份 README、開發指南、runbook 的結構要一致（P5.5-03）。用法：scripts/check-doc-sync.sh
# 只比數量：抓得到漏翻一整節、smoke 表少一列；抓不到同一列或同一段沒翻、翻錯。
set -euo pipefail
cd "$(dirname "$0")/.."

# 程式碼區塊外、以 "# " 開頭的行。區塊裡的 bash 註解也以 # 開頭，算進去就會誤報
headings() {
  awk '/^```/ { code = !code; next } !code && /^#+ / { n++ } END { print n + 0 }' "$1"
}

# smoke 表的步驟列：以 "| <數字> |" 開頭
smoke_rows() {
  awk '/^[|] [0-9]+ [|]/ { n++ } END { print n + 0 }' "$1"
}

failed=0
# check <名稱> <實際> <應該>：不同就記下失敗，繼續檢查其餘項目，一次列出全部
check() {
  if [ "$2" != "$3" ]; then
    echo "FAIL $1: $2, expected $3" >&2
    failed=1
  else
    echo "ok   $1: $2"
  fi
}

steps=$(grep -c '^expect ' scripts/smoke.sh || true)   # 0 筆時 grep 以 1 結束，set -e 會不印訊息就停
for guide in docs/development.md docs/development.zh-TW.md; do
  check "$guide smoke table rows" "$(smoke_rows "$guide")" "$steps"
done
check "README.zh-TW.md headings" "$(headings README.zh-TW.md)" "$(headings README.md)"
check "docs/development.zh-TW.md headings" "$(headings docs/development.zh-TW.md)" "$(headings docs/development.md)"
check "docs/deploy.zh-TW.md headings" "$(headings docs/deploy.zh-TW.md)" "$(headings docs/deploy.md)"
exit "$failed"
