---
type: regex
target: { source: file, path: pom.xml }
pattern: 'oauth2-resource-server|spring-security'
match: not_contains
---
