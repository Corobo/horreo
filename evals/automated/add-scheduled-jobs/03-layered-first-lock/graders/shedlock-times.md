---
type: regex
target: { source: file, path: src/main/resources/db/migration/V2__create_shedlock.sql }
pattern: 'lock_until\s+timestamp\s+not null'
flags: i
---
