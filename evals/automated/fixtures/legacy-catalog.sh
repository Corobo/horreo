#!/usr/bin/env bash
# Copies the legacy project of the upgrade evals, as committed, into the
# empty workspace: `legacy-catalog.sh [git]`. Its README is left out: it
# describes the project as the starting state of an eval. With `git`, the
# copy becomes a repository with one commit, which the upgrade asks for.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$here/../../.." && pwd)"
(cd "$repo/evals/upgrade-java-spring-boot/legacy-catalog" && git ls-files -z | xargs -0 tar -cf -) | tar -xf -
rm README.md
if [ "${1:-}" = git ]; then
  git init -q -b main
  git add -A
  git -c user.name=eval -c user.email=eval@example.invalid commit -q -m "Initial state"
fi
