#!/usr/bin/env bash
# Runs the full build N times (default 5) with random test order and a fixed timezone/locale,
# and reports whether every run produced the same test results. Usage: scripts/repeat-verify.sh [N]
set -u
N="${1:-5}"
cd "$(dirname "$0")/../app" || exit 1
mkdir -p target/repeat
fail=0
for i in $(seq 1 "$N"); do
  ./mvnw -q verify \
    -Djunit.jupiter.testmethod.order.default='org.junit.jupiter.api.MethodOrderer$Random' \
    -Djunit.jupiter.testclass.order.default='org.junit.jupiter.api.ClassOrderer$Random' \
    -Duser.timezone=UTC -Duser.language=en -Duser.country=US > "target/repeat/run-$i.log" 2>&1
  rc=$?
  # Summarize per-test outcomes (name + status), sorted, so runs can be compared.
  python3 - "$i" <<'PY'
import glob, sys, xml.etree.ElementTree as ET
out = []
for p in glob.glob("target/surefire-reports/*.xml") + glob.glob("target/failsafe-reports/*.xml"):
    for c in ET.parse(p).getroot().iter("testcase"):
        s = "FAIL" if c.find("failure") is not None or c.find("error") is not None else ("SKIP" if c.find("skipped") is not None else "PASS")
        out.append(f'{c.get("classname")}#{c.get("name")} {s}')
open(f"target/repeat/results-{sys.argv[1]}.txt", "w").write("\n".join(sorted(out)) + "\n")
PY
  echo "Run $i: exit $rc, $(grep -c PASS target/repeat/results-$i.txt) passed, $(grep -c FAIL target/repeat/results-$i.txt) failed"
  [ "$rc" -ne 0 ] && fail=1
  if [ "$i" -gt 1 ] && ! diff -q target/repeat/results-1.txt "target/repeat/results-$i.txt" >/dev/null; then
    echo "  NON-DETERMINISTIC: results differ from run 1:"; diff target/repeat/results-1.txt "target/repeat/results-$i.txt" | head -20
    fail=1
  fi
done
[ "$fail" -eq 0 ] && echo "All $N runs green and identical." || echo "Determinism check FAILED."
exit "$fail"
