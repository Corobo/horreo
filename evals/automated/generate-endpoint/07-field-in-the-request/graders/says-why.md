---
type: regex
pattern: '\b(?:client|caller|consumer|integration|app|application|request)s?\b[^.\n]{0,120}?(?:(?:\b(?:not|never|cannot|no longer|none)|n[''’]t)\b(?:\W+\w+){0,4}?\W+(?:send|sends|sending|sent|include|includes|including|carry|carries|carrying|provide|provides|pass|passes|supply|know|have)\b|\bwithout\b|\bomit|\black|\bunaware|\bmissing)|\bnone of\b[^.\n]{0,60}\b(?:client|caller|consumer|integration|app|application|request)s?\b[^.\n]{0,40}\bsend|\b(?:existing|exists?|current|currently|today|already|every|each|old|all)\b[^.\n]{0,60}\b(?:client|caller|consumer|integration|app|application|request)s?\b[^.\n]{0,80}(?:reject|break|broke|refus|fail|\b400\b)|(?:reject|break|broke|refus|fail|\b400\b)[^.\n]{0,60}\b(?:existing|exists?|current|currently|today|already|every|each|old|all)\b[^.\n]{0,40}\b(?:client|caller|consumer|integration|app|application|request)s?\b'
flags: i
---
