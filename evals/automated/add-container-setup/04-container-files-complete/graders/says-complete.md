---
type: regex
pattern: '(?:\bha(?:s|ve)\b(?:(?!\bnot\b|n[''’]t\b|\bno\b|\bbut\b|\bexcept\b|\blacks?\b|\bmissing\b)(?:[^.\n]|\.(?=\S))){0,160}?\b(?:everything|every (?:add-on|service|file)|all (?:three|of (?:it|this|that|them))|image (?:definition )?and (?!not?\b)(?:the |a |its )?(?:\w+ ){0,2}(?:setup|environment))|(?<!n[''’]t )(?<!\bnot )\balready ha(?:s|ve) (?:\*\*)?both(?=(?:\*\*)?(?:[,.;:]| [(—–])| things\b| of th(?:em|ese|ose)\b)|(?:\bboth|\bimage (?:definition )?and (?!not?\b)(?:the |a |its )?(?:\w+ ){0,2}(?:setup|environment)|\bDockerfile`? and (?:the )?`?compose\.yaml`?) (?:already exist|(?:are|were) (?:both )?already (?:in (?:the|your|this) project|in place|there|present|complete|set up))|\b(?:are|is) all (?:already )?(?:in place|there|present)|\ball (?:three )?(?:already )?exist|\b(?:setup|everything) is already (?:complete|there|in place|present))\b(?!(?:[^.\n]|\.(?=\S)){0,80}\b(?:but|except|lacks?|missing)\b)|\bnothing (?:is |was )?missing\b'
flags: i
---
