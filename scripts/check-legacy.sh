#!/usr/bin/env bash
# legacy/ is git-ignored (license), so Git can't show changes to it. This checks it against a committed checksum list.
#   Create the baseline once (before any migration work):  scripts/check-legacy.sh --init
#   Verify at any time:                                     scripts/check-legacy.sh
set -euo pipefail
cd "$(dirname "$0")/.."
manifest="docs/legacy-manifest.sha256"
current="$(find legacy -type f -print0 | sort -z | xargs -0 sha256sum)"
if [ "${1:-}" = "--init" ]; then
  printf '%s\n' "$current" > "$manifest"
  echo "Wrote $manifest ($(wc -l < "$manifest") files). Commit it."
  exit 0
fi
[ -f "$manifest" ] || { echo "No $manifest yet. Run: scripts/check-legacy.sh --init"; exit 1; }
if diff <(cat "$manifest") <(printf '%s\n' "$current") > /tmp/legacy-diff.txt; then
  echo "legacy/ unchanged ($(wc -l < "$manifest") files match the baseline)."
else
  echo "legacy/ CHANGED since the baseline:"; grep '^[<>]' /tmp/legacy-diff.txt | head -20; exit 1
fi
