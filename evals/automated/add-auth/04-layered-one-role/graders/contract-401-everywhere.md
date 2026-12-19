---
type: regex
target: { source: file, path: src/main/resources/openapi.yaml }
pattern: '''401'':\s*\n\s+\$ref: ''#/components/responses/Unauthorized'''
match: "count:3"
---
