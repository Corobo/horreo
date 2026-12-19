#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../../fixtures/example.sh" java-layered-catalog
mkdir -p doc/adr
cat > doc/adr/0001-record-architecture-decisions.md <<'EOF'
# 1. Record architecture decisions

Status: accepted
Date: 2026-03-02
Deciders: catalog team

## Context

Decisions about this service were made in chat and forgotten.

## Decision

Each decision that is hard to reverse gets a short record in this folder,
numbered in order.

## Consequences

- A new team member can read why the service is the way it is.
- Writing the record takes a few minutes per decision.
EOF
cat > doc/adr/0002-identify-products-with-uuids.md <<'EOF'
# 2. Identify products with UUIDs

Status: accepted
Date: 2026-03-09
Deciders: catalog team

## Context

Other services keep references to products and create them in bulk
imports before the catalog has stored them.

## Decision

A product is identified by a random UUID, assigned by the service.

## Consequences

- Ids can be created by importers without a round trip.
- Ids are longer than a sequence number and say nothing about order.
EOF
cat > doc/adr/0003-keep-prices-in-cents.md <<'EOF'
# 3. Keep prices in cents

Status: accepted
Date: 2026-04-20
Deciders: catalog team

## Context

Prices stored as decimals were rounded differently by each client.

## Decision

A price is a whole number of cents, in the API and in the database.

## Consequences

- No rounding inside the service.
- Clients format the amount themselves.
EOF
