#!/bin/sh
# Fails if any commit message reachable from the given revision (default
# HEAD) carries AI attribution. Keep the patterns in sync with
# .githooks/commit-msg.

revision="${1:-HEAD}"
patterns='co-authored-by:|generated with \[claude code\]|claude-session:'

if ! git rev-parse --verify --quiet "$revision" >/dev/null; then
  echo "attribution: no commits to check"
  exit 0
fi

failed=0
for commit in $(git log --format=%H "$revision"); do
  if git log -1 --format=%B "$commit" | grep -qiE "$patterns"; then
    echo "attribution: $(git log -1 --format='%h %s' "$commit")" >&2
    failed=1
  fi
done

if [ "$failed" -ne 0 ]; then
  echo "attribution: commits with AI attribution found (see AGENTS.md)" >&2
  exit 1
fi
echo "attribution: OK ($(git rev-list --count "$revision") commits)"
