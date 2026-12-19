---
type: regex
target: { source: file, path: pom.xml }
pattern: '<artifactId>spring-boot-starter-opentelemetry</artifactId>'
match: "count:1"
---
