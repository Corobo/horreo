---
type: regex
target: { source: file, path: src/main/resources/db/migration/V9__create_payment_summary.sql }
pattern: 'amount_cents\s+bigint\s+not null'
flags: i
match: not_contains
---
