---
type: regex
target: { source: file, path: src/main/resources/asyncapi.yaml }
pattern: '\n {6}name: io\.github\.corobo\.shop\.orders\.order-cancelled\.v1\n'
match: "count:1"
---
