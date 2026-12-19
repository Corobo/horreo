---
type: regex
target: { source: file, path: .github/workflows/ci.yml }
pattern: '\n  image:\s*\n'
match: "count:1"
---
