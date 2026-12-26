---
type: regex
pattern: '\b(?:clients?|callers?|consumers?|integrations?|apps|applications|(?:existing|current|old|today[’'']s) requests)\b[^.\n]{0,120}?(?:(?:\b(?:not|never|cannot|no longer|none)|n[''’]t)\b(?:\W+\w+){0,4}?\W+(?:send|sends|sending|sent|include|includes|including|carry|carries|carrying|provide|provides|pass|passes|supply|know)\b|\bwithout\b|\bomit|\black|\bunaware|\bmissing)|\bno(?:ne of)?\b[^.\n]{0,60}\b(?:client|caller|consumer|integration|app|application|request)s?\b[^.\n]{0,40}\bsend|\b(?:existing|exists?|current|currently|today(?:[’'']s)?|already|every|each|old|all)\b[^.\n]{0,60}\b(?:client|caller|consumer|integration|app|application|request)s?\b[^.\n]{0,80}(?:reject|break|broke|refus|fail|\b400s?\b)|(?:reject|break|broke|refus|fail|\b400s?\b)[^.\n]{0,60}\b(?:existing|exists?|current|currently|today(?:[’'']s)?|already|every|each|old|all)\b[^.\n]{0,40}\b(?:client|caller|consumer|integration|app|application|request)s?\b'
flags: i
---
