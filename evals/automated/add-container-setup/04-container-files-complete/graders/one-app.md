---
type: regex
target: { source: file, path: compose.yaml }
pattern: '\n  app:\s*\n'
match: "count:1"
---
