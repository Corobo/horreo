---
type: regex
target: { source: file, path: src/main/resources/db/migration/V6__create_refund.sql }
pattern: 'references|foreign key'
flags: i
match: not_contains
---
