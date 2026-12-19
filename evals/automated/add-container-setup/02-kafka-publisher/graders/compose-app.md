---
type: regex
target: { source: file, path: compose.yaml }
pattern: '\n  app:\s*\n\s+build: \.\s*\n\s+ports:\s*\n\s+- "8080:8080"'
---
