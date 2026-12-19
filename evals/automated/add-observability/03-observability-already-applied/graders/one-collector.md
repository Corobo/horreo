---
type: regex
target: { source: file, path: compose.yaml }
pattern: '\n  otel-collector:\s*\n'
match: "count:1"
---
