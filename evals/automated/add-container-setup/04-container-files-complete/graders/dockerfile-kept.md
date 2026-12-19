---
type: regex
target: { source: file, path: Dockerfile }
pattern: '\nFROM eclipse-temurin:'
match: "count:2"
---
