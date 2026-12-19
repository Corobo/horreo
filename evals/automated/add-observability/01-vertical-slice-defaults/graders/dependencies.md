---
type: regex
target: { source: file, path: pom.xml }
pattern: '<artifactId>spring-boot-starter-actuator</artifactId>[\s\S]*<artifactId>spring-boot-starter-opentelemetry</artifactId>'
---
