---
type: regex
target: { source: file, path: .github/workflows/ci.yml }
pattern: '\n  build:\s*\n'
match: "count:1"
---
