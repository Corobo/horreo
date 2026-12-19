---
type: regex
target: { source: file, path: pom.xml }
pattern: '<artifactId>spring-boot-starter-opentelemetry-test</artifactId>\s*<scope>test</scope>[\s\S]*<artifactId>opentelemetry-sdk-testing</artifactId>\s*<scope>test</scope>'
---
