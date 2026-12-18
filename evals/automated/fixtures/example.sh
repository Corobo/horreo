#!/usr/bin/env bash
# Copies one example of the repository, as committed, into the empty
# workspace: `example.sh <name>`. Build output is left out.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$here/../../.." && pwd)"
(cd "$repo/examples/$1" && git ls-files -z | xargs -0 tar -cf -) | tar -xf -
