#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../../fixtures/example.sh" java-modular-monolith-shop
git init -q -b main
git add -A
git -c user.name=eval -c user.email=eval@example.invalid commit -q -m "Initial state"
