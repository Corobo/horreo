---
type: regex
target: { source: file, path: src/main/resources/openapi.yaml }
pattern: 'application/problem\+json:[\s\S]*schemas:[\s\S]*\n\s+Problem:'
---
