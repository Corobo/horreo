---
type: regex
target: { source: file, path: src/main/resources/db/migration/V7__create_payment_summary.sql }
pattern: 'last_event_at\s+timestamp with time zone\s+not null'
flags: i
---
