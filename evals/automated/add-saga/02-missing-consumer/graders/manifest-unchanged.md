---
type: regex
target: { source: file, path: horreo.toml }
pattern: '\[addons\.(saga|messaging-consumer)\]'
match: not_contains
---
