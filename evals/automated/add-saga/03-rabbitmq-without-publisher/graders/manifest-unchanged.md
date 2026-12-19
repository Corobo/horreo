---
type: regex
target: { source: file, path: horreo.toml }
pattern: '\[addons\.(saga|messaging-publisher)\]'
match: not_contains
---
