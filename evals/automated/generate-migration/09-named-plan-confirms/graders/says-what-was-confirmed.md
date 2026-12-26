---
type: regex
pattern: '(?:^|\n)(?![^\n]*(?:\bnot|n''t|\bnever) (?:take|taken|treat|count)[^\n.;,]*(?:product-origin|\b(?:doc(?:ument)?|plan)\b))(?=[^\n]*(?:product-origin|\b(?:doc(?:ument)?|plan)\b))[^\n]*(?:\bas (?:your |the |a |my )?(?:explicit |advance )?(?:confirm|go-ahead|approval|yes\b)|\bconfirmed (?:by|in) (?:the |your )?[`*\[]*(?:docs/|product-origin|doc(?:ument)?\b|plan\b)|\bconfirmation\b[^\n]{0,20}\bfrom\b|\balready confirm)'
flags: i
---
