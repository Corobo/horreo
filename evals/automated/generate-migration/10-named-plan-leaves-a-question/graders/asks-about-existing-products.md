---
type: regex
pattern: '\b(?:which|what|how)\b[^\n?]*\b(?:existing|already|current (?:products|rows)|(?:products|rows) in)\b[^\n?]*\?|\b(?:existing|already|current (?:products|rows)|(?:products|rows) in)\b[^\n?]*\b(?:which|what|how)\b[^\n?]*\?|(?:^|\n)(?=[^\n?]*\b(?:existing|already|current (?:products|rows)|(?:products|rows) in)\b)[^\n?]*\b(?:API|IMPORT)\b[^\n?]*\bor\b[^\n?]*\b(?:API|IMPORT)\b[^\n?]*\?|\b(?:tell me|let me know)\b[^\n]*\b(?:which|what|how)\b[^\n]*\b(?:existing|already|current (?:products|rows)|(?:products|rows) in)\b|\bneed\b[^\n]*\b(?:value|origin)\b[^\n]*\b(?:existing|already|current (?:products|rows)|(?:products|rows) in)\b'
flags: i
---
