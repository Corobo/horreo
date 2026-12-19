---
type: regex
target: { source: file, path: horreo.toml }
pattern: '\[addons\.messaging-consumer\]\n(?:[a-z][^\n]*\n)*?idempotency = "inbox"'
---
