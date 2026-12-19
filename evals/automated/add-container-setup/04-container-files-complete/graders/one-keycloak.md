---
type: regex
target: { source: file, path: compose.yaml }
pattern: '\n  keycloak:\s*\n'
match: "count:1"
---
