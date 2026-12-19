---
type: regex
target: { source: file, path: .github/workflows/ci.yml }
pattern: 'skipTests|continue-on-error'
match: not_contains
---
