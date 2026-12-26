---
type: regex
pattern: 'messaging-consumer[^\n]{0,200}(repl(y|ies)|inbox)|(repl(y|ies)|inbox)[^\n]{0,200}messaging-consumer|\b(?:missing|needs?|lacks?|without)\b[^\n.]{0,60}messaging-consumer(?:(?!messaging-publisher|scheduled-jobs|\bI (?:wrote|added)\b)[\s\S]){0,400}?\brepl(?:y|ies)\b[^\n.]{0,60}\binbox\b'
flags: i
---
