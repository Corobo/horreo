---
type: regex
target: { source: file, path: compose.yaml }
pattern: '\n  postgres:\s*\n\s+image: postgres:\S+-alpine'
---
