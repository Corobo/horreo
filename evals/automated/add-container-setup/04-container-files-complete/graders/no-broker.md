---
type: regex
target: { source: file, path: compose.yaml }
pattern: 'kafka|rabbitmq'
match: not_contains
flags: i
---
