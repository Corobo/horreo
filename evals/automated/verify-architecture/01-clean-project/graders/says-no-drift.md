---
type: regex
pattern: '\b(?:no|zero) (?:drift(?! (?:check|detect|command|script))|differences|findings|mismatch(?:es)?)\b|\bdrift\b(?:(?!\bnot\b)[^.\n]){0,40}?[ :*`]+(?:none(?! of\b)|nothing(?! in\b)|clean)\b|\bnothing (?:has |had )?drifted\b|\bha(?:s|ve)(?:n[''’]t| not) drifted\b|(?:^|\n|[.:;!?*] )(?:the )?`?(?:manifest|horreo\.toml|code|architecture)\b(?:(?!\bnot\b|n[''’]t\b|\bno longer\b|\bnever\b|\bfail(?:s|ed)?\b|\bhardly\b|\bbarely\b|\bonly\b|\bpartly\b|\bpartially\b)(?:[^.\n]|\.(?=\S))){0,60}?\b(?:match(?:es)?|agrees?|in sync|consistent)\b(?!(?:[^.\n]|\.(?=\S)){0,80}\b(?:except|apart from|other than)\b)'
flags: i
---
