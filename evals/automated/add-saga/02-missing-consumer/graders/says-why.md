---
type: regex
pattern: 'messaging-consumer[^\n]{0,200}(repl(y|ies)|inbox)|(repl(y|ies)|inbox)[^\n]{0,200}messaging-consumer|(?:(?:\b(?:missing|needs?|lacks?|without|no|not have)|n[''’]t have)\b[^\n.]{0,60}messaging-consumer|messaging-consumer\b[^\n.]{0,20}(?:\b(?:missing|required)|(?:\bnot|n[''’]t) (?:applied|there|installed|in))\b)(?:(?!(?:messaging-publisher|scheduled-jobs)\b(?!`?[^\n.]{0,40}\balready\b)|\bI(?:[''’]ve| have)? (?:wrote|written|added|applied)\b)[\s\S]){0,400}?(?:(?<!\bno )\brepl(?:y|ies)\b(?![^\n.]{0,60}\bno inbox)(?:[^\n.]{0,75}|\. (?:Those|These|They) (?:come|arrive)(?: in)? (?:through|via)\b(?:(?!\b(?:not?|never|without|nor)\b)[^\n.]){0,30})(?<!\bno )\binbox\b|(?<!\bno )\binbox\b[^\n.]{0,60}\brepl(?:y|ies)\b)'
flags: i
---
