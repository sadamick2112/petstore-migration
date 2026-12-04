#!/usr/bin/env bash
# Locks the approved contract/acceptance tests (derived from the legacy app) against AI edits.
# Unit tests elsewhere under src/test/ are NOT blocked: Claude writes them during each slice (TDD).
#
# Locked:   any path containing /src/test/ AND /contract/ (new and existing files alike)
#
# Unlock for the approved test-authoring step:   touch .claude/TESTS_UNLOCKED
# Re-lock after review and commit:               rm .claude/TESTS_UNLOCKED
# (Claude cannot create the marker: .claude/** is in the permissions deny list.)

input="$(cat)"
file_path="$(printf '%s' "$input" | python3 -c 'import sys,json; print(json.load(sys.stdin).get("tool_input",{}).get("file_path",""))' 2>/dev/null)"

case "$file_path" in
  */src/test/*/contract/*)
    if [ ! -f "$CLAUDE_PROJECT_DIR/.claude/TESTS_UNLOCKED" ]; then
      echo "BLOCKED: $file_path is in the locked contract-test folder. Contract tests can only be created or changed in the human-approved test-authoring step. Do not create, change, or delete files here, and do not change tests to make code pass: fix the production code instead. If you believe a contract test is wrong or missing, stop and explain why to the human with evidence from the legacy code." >&2
      exit 2
    fi
    ;;
esac
exit 0