#!/usr/bin/env bash
# Summarises the PIT report: mutation score and surviving mutants grouped by class and line.
# Usage: tools/pit_summary.sh [path/to/mutations.xml]
# Run `./gradlew :engine:pitest` first. Needs only Git Bash tools (grep, sed, sort, uniq).
set -euo pipefail

report="${1:-engine/build/reports/pitest/mutations.xml}"
if [ ! -f "$report" ]; then
  echo "Report not found: $report (run ./gradlew :engine:pitest first)" >&2
  exit 1
fi

# PIT writes one <mutation ...>...</mutation> element per line.
total=$(grep -c '<mutation ' "$report" || true)
killed=$(grep -c "status='KILLED'" "$report" || true)
timed_out=$(grep -c "status='TIMED_OUT'" "$report" || true)
survived=$(grep -c "status='SURVIVED'" "$report" || true)
no_coverage=$(grep -c "status='NO_COVERAGE'" "$report" || true)
detected=$((killed + timed_out))

if [ "$total" -eq 0 ]; then
  echo "No mutations in $report" >&2
  exit 1
fi

score=$(( (detected * 1000 + total / 2) / total ))
echo "Mutation score: $detected/$total ($((score / 10)).$((score % 10))%)"
echo "Killed: $killed, timed out: $timed_out, survived: $survived, no coverage: $no_coverage"
echo
echo "Surviving mutants (class:line, status, mutator, description):"
# grep exits 1 when there are no survivors; that is a valid result, not a failure.
survivors=$(
  { grep -E "status='(SURVIVED|NO_COVERAGE)'" "$report" || true; } \
    | sed -E "s/.*status='([A-Z_]+)'.*<mutatedClass>([^<]*)<\/mutatedClass><mutatedMethod>([^<]*)<\/mutatedMethod>.*<lineNumber>([0-9]+)<\/lineNumber><mutator>[^<]*\.([A-Za-z_]+)<\/mutator>.*<description>([^<]*)<\/description>.*/\2:\4|\1|\3|\5|\6/" \
    | sed 's/^dev\.stackfall\.engine\.//' \
    | sort -t: -k1,1 -k2,2n \
    | awk -F'|' '{
        split($1, a, ":")
        if (a[1] != cls) { cls = a[1]; print "\n" cls }
        printf "  line %-4s %-12s %s: %s (%s)\n", a[2], $2, $3, $5, $4
      }'
)
if [ -z "$survivors" ]; then
  echo "  none"
else
  echo "$survivors"
fi
