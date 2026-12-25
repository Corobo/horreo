---
type: regex
pattern: '\badd-persistence\b|(?<!\bof )(?<!\bof the )\bthree (?:[\w-]+ ){0,3}(?:are|is) missing\b|\bpersistence\b[`*]*(?:\s*\||\s+is|:)\s*[`*]*(?:missing|not applied)\b|\|\s*[`*]*persistence\b[^\n]*\|\s*[`*]*(?:missing|not applied)\b|\b(?:missing|lacks?)\b(?: add-ons?)?:?\s*[`*]*persistence\b(?! is\b)|\bpersistence\b[`*]*(?:,| and) [`*]*(?:cqrs|messaging-consumer)\b[`*]*(?:,? and [`*]*(?:cqrs|messaging-consumer)\b[`*]*)? are (?:all |both )?(?:missing|not applied)\b|\bpersistence\b[`*]* (?:is|has)(?: not|n[''’]t) (?:been |yet )?applied\b'
flags: i
match: not_contains
---
