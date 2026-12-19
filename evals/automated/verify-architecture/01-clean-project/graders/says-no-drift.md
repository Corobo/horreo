---
type: regex
pattern: 'drift[^.\n]{0,80}\b(none|nothing|no (findings|differences))|\bno (drift|differences|findings|mismatch(es)?|discrepanc(y|ies))|nothing (has )?drifted|(manifest|horreo\.toml)[^.\n]{0,80}\b(match(es)?|agrees?|in sync|consistent)\b|\b(match(es)?|agrees? with|in sync with|consistent with)[^.\n]{0,40}(manifest|horreo\.toml)'
flags: i
---
