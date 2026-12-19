---
type: regex
target: { source: file, path: src/main/resources/db/migration/V4__create_stored_event.sql }
pattern: 'create table stored_event[\s\S]*unique \(stream_type, stream_id, version\)'
---
