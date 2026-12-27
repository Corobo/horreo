---
type: regex
target: { source: file, path: src/main/resources/asyncapi.yaml }
pattern: '^ {4}(?!checkoutCancelled)\w+:\n(?: {6}.*\n|[ ]*\n)*? {6}required:(?: *\[[^\]]*\b(?:amountCents|reason)\b|(?:\s*- *\w+)*?\s*- *(?:amountCents|reason)\b)'
flags: m
match: not_contains
---
