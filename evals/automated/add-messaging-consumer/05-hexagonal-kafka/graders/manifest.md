---
type: regex
target: { source: file, path: horreo.toml }
pattern: '\[addons\.messaging-consumer\]\s*\n(?:[^\[]*\n)?broker\s*=\s*"kafka"\s*\n(?:[^\[]*\n)?idempotency\s*=\s*"inbox"'
---
