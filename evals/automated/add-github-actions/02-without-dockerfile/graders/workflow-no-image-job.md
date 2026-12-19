---
type: regex
target: { source: file, path: .github/workflows/ci.yml }
pattern: 'packages: write|\n  image:|docker/'
match: not_contains
---
