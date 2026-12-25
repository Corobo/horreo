---
type: regex
target: { source: file, path: pom.xml }
pattern: '<(?:dependency|plugin)>'
match: "count:6"
---
