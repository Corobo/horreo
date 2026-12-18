---
type: regex
target: { source: file, path: horreo.toml }
pattern: '\[addons\.persistence\]\s*\n(?:[^\[]*\n)?database\s*=\s*"postgresql"\s*\n(?:[^\[]*\n)?migrations\s*=\s*"flyway"'
---
