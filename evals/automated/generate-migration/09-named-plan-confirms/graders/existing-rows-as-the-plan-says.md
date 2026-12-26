---
type: regex
target: trace
pattern: '"type":"tool_use"[^\n]*V2__\w+\.sql[^\n]*(?:\bdefault|\bset(?:\s|\\n)+origin(?:\s|\\n)*=)(?:\s|\\n)*''IMPORT'''
flags: i
---
