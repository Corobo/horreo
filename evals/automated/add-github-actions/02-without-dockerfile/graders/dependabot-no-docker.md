---
type: regex
target: { source: file, path: .github/dependabot.yml }
pattern: 'docker'
match: not_contains
---
