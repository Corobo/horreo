#!/usr/bin/env bash
set -euo pipefail
fixtures="$(dirname "${BASH_SOURCE[0]}")/../../fixtures"
source "$(dirname "${BASH_SOURCE[0]}")/../../fixtures/example.sh" java-layered-catalog
mkdir -p docs
cp "$fixtures/product-origin/without-existing-products.md" docs/product-origin.md
