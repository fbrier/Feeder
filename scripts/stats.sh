#!/usr/bin/env bash
# Prints Feeder News' daily counters for the last 14 days, read from the debug
# build on the connected phone:
#
#   date opened collapsed hidden incoming
#
# then a total line with the share of incoming articles collapsed or hidden.
# Needs adb and sqlite3, both in the Android SDK's platform-tools.
set -euo pipefail

PKG=com.nononsenseapps.feeder.debug
DB=rssDatabase
DAYS=14

die() {
  echo "stats.sh: $*" >&2
  exit 1
}

if [[ -n ${ANDROID_HOME:-} ]]; then
  PATH="$ANDROID_HOME/platform-tools:$PATH"
fi
for tool in adb sqlite3; do
  command -v "$tool" >/dev/null || die "$tool not found: put the Android SDK's platform-tools on PATH or set ANDROID_HOME"
done

state=$(adb get-state 2>&1) || die "adb: $state (set ANDROID_SERIAL if several devices are attached)"
# When the package is missing, run-as prints its error to stdout, which would be saved as the database
[[ $(adb shell pm path "$PKG" 2>/dev/null) == package:* ]] ||
  die "$PKG is not installed: install the debug build with ./gradlew installFdroidDebug"

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

adb exec-out run-as "$PKG" cat "databases/$DB" >"$tmp/$DB"
[[ $(head -c 15 "$tmp/$DB") == "SQLite format 3" ]] ||
  die "could not copy the database: $(head -n 1 "$tmp/$DB")"
# Recent changes may still be in the WAL. The -shm index is rebuilt from it, so it isn't copied.
if adb shell run-as "$PKG" test -f "databases/$DB-wal" 2>/dev/null; then
  adb exec-out run-as "$PKG" cat "databases/$DB-wal" >"$tmp/$DB-wal"
fi

query() {
  sqlite3 -batch -noheader -separator ' ' "$tmp/$DB" "$1"
}

has_counters=$(query "SELECT 1 FROM sqlite_master WHERE name = 'daily_counts'")
[[ -n $has_counters ]] ||
  die "the installed debug build has no daily counters: reinstall it with ./gradlew installFdroidDebug"

# The last $DAYS days in this computer's time zone, oldest first; days with no row count as zero
days="WITH RECURSIVE days(d) AS (
    SELECT date('now', 'localtime', '-$((DAYS - 1)) days')
    UNION ALL SELECT date(d, '+1 day') FROM days WHERE d < date('now', 'localtime')
  ),
  counts AS (
    SELECT d,
      coalesce(opened, 0) AS opened,
      coalesce(collapsed, 0) AS collapsed,
      coalesce(hidden, 0) AS hidden,
      coalesce(incoming, 0) AS incoming
    FROM days LEFT JOIN daily_counts ON day = d
  )"

echo "date opened collapsed hidden incoming"
query "$days SELECT d, opened, collapsed, hidden, incoming FROM counts ORDER BY d;"
query "$days SELECT 'total', sum(opened), sum(collapsed), sum(hidden), sum(incoming),
    (CASE WHEN sum(incoming) > 0
      THEN round(100.0 * (sum(collapsed) + sum(hidden)) / sum(incoming), 1)
      ELSE 0 END) || '% collapsed or hidden,',
    'opened on', sum(opened > 0), 'of $DAYS days'
  FROM counts;"
