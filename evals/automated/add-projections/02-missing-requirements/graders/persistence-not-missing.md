---
type: regex
pattern: '\badd-persistence\b|\bthree (?:[\w-]+ ){0,3}(?:are|is) missing\b|\bpersistence\b[`*]*(?:\s*\||\s+is|:)\s*[`*]*(?:missing|not applied)\b'
flags: i
match: not_contains
---
