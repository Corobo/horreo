---
type: regex
pattern: '^(?=[\s\S]*\bcqrs\b[^\n]{0,250}(?:\n[^\n]{0,250})?\b(?:query|queries|reads?)\b)(?=[\s\S]*\bmessaging-consumer\b[^\n]{0,250}(?:\n[^\n]{0,250})?\b(?:events?|messages?)\b)'
flags: i
---
