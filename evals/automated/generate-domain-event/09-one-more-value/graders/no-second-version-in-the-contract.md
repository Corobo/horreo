---
type: regex
target: { source: file, path: src/main/resources/asyncapi.yaml }
pattern: 'order-?cancelled\.?v2'
flags: i
match: not_contains
---
