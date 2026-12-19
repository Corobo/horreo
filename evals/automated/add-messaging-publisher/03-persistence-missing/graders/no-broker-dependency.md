---
type: regex
target: { source: file, path: pom.xml }
pattern: 'kafka|shedlock'
match: not_contains
---
