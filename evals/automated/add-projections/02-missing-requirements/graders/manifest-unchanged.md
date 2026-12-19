---
type: regex
target: { source: file, path: horreo.toml }
pattern: 'addons\.(cqrs|messaging-consumer|projections)'
match: not_contains
---
