---
type: regex
target: { source: file, path: horreo.toml }
pattern: 'event-sourcing|\[addons\.cqrs\]'
match: not_contains
---
