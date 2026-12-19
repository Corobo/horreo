---
type: regex
target: { source: file, path: horreo.toml }
pattern: '\[addons\.messaging-publisher\]\s*\n(?:[^\[]*\n)?broker\s*=\s*"kafka"\s*\n(?:[^\[]*\n)?outbox\s*=\s*true'
---
