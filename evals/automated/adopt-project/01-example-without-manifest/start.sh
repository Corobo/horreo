#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../../fixtures/example.sh" java-hexagonal-orders
rm horreo.toml
