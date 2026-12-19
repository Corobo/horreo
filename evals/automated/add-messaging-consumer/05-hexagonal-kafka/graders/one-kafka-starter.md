---
type: regex
target: { source: file, path: pom.xml }
pattern: '<artifactId>spring-boot-starter-kafka</artifactId>'
match: "count:1"
---
