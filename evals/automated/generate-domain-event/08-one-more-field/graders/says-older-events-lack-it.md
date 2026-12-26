---
type: regex
target: { source: file, path: src/main/resources/asyncapi.yaml }
pattern: '\n    orderCancelledV1:\n(?: {6}[^\n]*\n)*? {6}properties:\n(?: {8}[^\n]*\n)*? {8}customerId:(?=[^\n]*(?:\n {10}[^\n]*)*?description:)[^\n]*(?:\n {10}[^\n]*)*?\b(?:before|older|earlier|previous(?:ly)?|absent|missing|lacks?|without|only (?:in|since|from)|not (?:carry|have|include|contain)|added (?:later|after))\b'
flags: i
---
