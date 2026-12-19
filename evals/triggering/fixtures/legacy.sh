#!/usr/bin/env bash
# The legacy project of the upgrade evals (Java 8, Spring Boot 2), as
# committed, copied into the empty workspace.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$here/../../.." && pwd)"
(cd "$repo/evals/upgrade-java-spring-boot/legacy-catalog" && git ls-files -z | xargs -0 tar -cf -) | tar -xf -
