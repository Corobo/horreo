---
type: regex
target: { source: file, path: pom.xml }
pattern: 'rabbitmq|amqp'
match: not_contains
---
