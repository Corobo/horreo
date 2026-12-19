---
type: regex
target: { source: file, path: compose.yaml }
pattern: '\n  kafka:\s*\n\s+image: apache/kafka:\d'
---
