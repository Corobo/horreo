---
type: regex
target: { source: file, path: src/main/resources/asyncapi.yaml }
pattern: '^ {4}orderCancellationRequested\w*:\n(?: {6}.*\n|[ ]*\n)*? {6}required:'
flags: m
match: not_contains
---
