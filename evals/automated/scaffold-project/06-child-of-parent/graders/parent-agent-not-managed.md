---
type: regex
target: { source: file, path: pom.xml }
pattern: '<pluginManagement>(?:(?!</pluginManagement>)[\s\S])*maven-dependency-plugin'
match: not_contains
---
