#!/usr/bin/env bash
set -euo pipefail
fixtures="$(dirname "${BASH_SOURCE[0]}")/../../fixtures"
source "$(dirname "${BASH_SOURCE[0]}")/../../fixtures/example.sh" java-layered-catalog
mkdir -p docs
cp "$fixtures/drop-price/accepted-in-the-document.md" docs/drop-price.md
