---
type: regex
target: { source: file, path: src/main/resources/openapi.yaml }
pattern: 'deliveryNote'
flags: i
match: not_contains
---
