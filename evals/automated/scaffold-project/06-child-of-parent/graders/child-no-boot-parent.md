---
type: regex
target: { source: file, path: services/stock-service/pom.xml }
pattern: 'spring-boot-starter-parent|<archunit\.version>|<java\.version>'
match: not_contains
---
