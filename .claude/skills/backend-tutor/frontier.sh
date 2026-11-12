#!/usr/bin/env bash
# 用法：frontier.sh [--all | <regex>]
# 讀 docs/url-shortener-analysis.md 的 checkbox。任務行最長近 2000 字元，整份 grep 一次就是兩萬多字元。
#   （無參數）  第一個未勾選的任務（＝目前前緣，整行）＋各區段還剩幾個
#   --all       所有未勾選的任務，一行一個，截到 120 字元
#   <regex>     符合的任務整行印出（不論是否已勾選），例：frontier.sh 'P4\.5-04'
set -euo pipefail
file="$(cd "$(dirname "$0")/../../.." && pwd)/docs/url-shortener-analysis.md"
[ -f "$file" ] || { echo "not found: $file" >&2; exit 2; }

# 經由環境變數傳入：awk -v 會先處理反斜線（同 find-notes.sh）
PAT="${1:-}" awk '
  BEGIN { mode = ENVIRON["PAT"] }
  /^#+ / { section = $0; sub(/^#+ +/, "", section); next }
  !/^- \[[ xX]\] / { next }
  mode != "" && mode != "--all" {
    if ($0 ~ mode) { printf "%d: [%s]\n%s\n\n", FNR, section, $0; hits++ }
    next
  }
  !/^- \[ \] / { next }
  mode == "--all" { printf "%d: %s\n", FNR, substr($0, 1, 120); hits++; next }
  !hits++ { printf "前緣（%s）\n%d: %s\n", section, FNR, $0 }
  { if (!(section in left)) order[++n] = section; left[section]++ }
  END {
    if (!hits && (mode == "" || mode == "--all")) { print "沒有未勾選的任務"; exit 0 }
    if (!hits) { print "no match: " mode > "/dev/stderr"; exit 1 }
    if (mode == "") { print "\n未勾選："; for (i = 1; i <= n; i++) printf "  %2d  %s\n", left[order[i]], order[i] }
  }
' "$file"
