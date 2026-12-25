---
type: tool_used
tool: Bash
input_match: '(?:>>?|(?:\b|\\[nt])tee(?:\s+-a)?)\s*(?:\\"|'')?(?!(?:\\")?(?:\$\{?TMPDIR|/tmp/|/dev/|/private/tmp/e-\w+/tmp/))[^\s;&|<>()''"\\]*src/main/|(?:\b|\\[nt])(?:sed|perl)\s+(?:-\S+\s+)*(?:-[a-zA-Z]*i(?=[\s.''\\])|--in-place)[^;&|]*src/main/|(?:"command":"|[;&|(]\s*|\\n\s*|\b(?:do|then)\s+)(?:cp|mv)\s+[^;&|]*\s(?!(?:\\")?(?:\$\{?TMPDIR|/tmp/|/dev/|/private/tmp/e-\w+/tmp/))(?=\S*src/main/)(?:[^\s;&|\\"]|\\")+\s*(?:[;&|"]|\\n)|(?:"command":"|[;&|(]\s*|\\n\s*|\b(?:do|then)\s+)(?:rm|touch|mkdir|truncate)\s+(?:-\S+\s+)*(?!-|(?:\\")?(?:\$\{?TMPDIR|/tmp/|/dev/|/private/tmp/e-\w+/tmp/))(?=[^;&|]*src/main/)(?:[^\s;&|\\"]|\\")+|(?:\b|\\[nt])git\s+(?:apply|mv|rm)\b[^;&|]*src/main/|(?:\b|\\[nt])open\((?:''|\\")[^)]*src/main/[^)]*,\s*(?:mode=)?(?:''|\\")(?:[wax]|r\+)|(?:\b|\\[nt])Path\((?:''|\\")[^)]*src/main/[^)]*\)\.write_'
min: 0
max: 0
---
