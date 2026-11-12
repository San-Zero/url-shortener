#!/usr/bin/env bash
# 用法：find-notes.sh <regex> [--full]
# 在 references/*.md 裡找提到 <regex> 的條目。一個條目是一個頂層 bullet，到下一個頂層 bullet 或標題為止。
# 預設每個條目印一行（檔名:行號: 開頭）；--full 印出整個條目。
set -euo pipefail
[ $# -ge 1 ] || { echo "usage: $0 <regex> [--full]" >&2; exit 2; }
dir="$(cd "$(dirname "$0")" && pwd)/references"

# 經由環境變數傳入：awk -v 會先處理反斜線，'P4\.5' 會變成 'P4.5' 並印出警告
PAT="$1" awk -v full="${2:-}" '
  BEGIN { pat = ENVIRON["PAT"] }
  function flush() {
    if (block != "" && block ~ pat) {
      if (full == "--full") printf "── %s:%d\n%s\n\n", name, start, block
      else printf "%s:%d: %s\n", name, start, substr(head, 1, 140)
      hits++
    }
    block = ""
  }
  FNR == 1 { flush(); name = FILENAME; sub(".*/", "", name) }
  /^- /    { flush(); start = FNR; head = $0; block = $0; next }
  /^#/     { flush(); next }
  block != "" { block = block "\n" $0 }
  END { flush(); if (!hits) { print "no match: " pat > "/dev/stderr"; exit 1 } }
' "$dir"/*.md
