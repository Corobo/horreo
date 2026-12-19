---
type: regex
target: { source: file, path: compose.yaml }
pattern: 'keycloak|otel-collector|rabbitmq'
match: not_contains
flags: i
---
