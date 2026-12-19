#!/usr/bin/env bash
# One example of the repository without its manifest, as a project that
# was never described to horreo: `unmanaged.sh <name>`.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$here/../../automated/fixtures/example.sh" "$1"
rm horreo.toml
