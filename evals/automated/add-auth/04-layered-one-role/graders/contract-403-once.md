---
type: regex
target: { source: file, path: src/main/resources/openapi.yaml }
pattern: '''403'':\s*\n\s+\$ref: ''#/components/responses/Forbidden'''
match: "count:1"
---
