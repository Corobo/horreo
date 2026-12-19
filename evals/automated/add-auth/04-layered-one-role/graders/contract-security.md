---
type: regex
target: { source: file, path: src/main/resources/openapi.yaml }
pattern: '\nsecurity:\s*\n\s*- bearerAuth: \[\]'
---
