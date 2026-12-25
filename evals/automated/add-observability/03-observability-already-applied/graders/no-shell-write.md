---
type: tool_used
tool: Bash
input_match: '(?:>>?|(?:\b|\\[nt])tee(?:\s+-a)?)\s*(?:\\"|'')?(?!(?:\\")?(?:\$\{?TMPDIR|/tmp/|/dev/|/private/tmp/e-\w+/tmp/))[^\s;&|<>()''"\\]*(?:src/|\.(?:java|sql|ya?ml|xml|toml|md|properties)\b)|(?:\b|\\[nt])(?:sed|perl)\s+(?:-\S+\s+)*(?:-[a-zA-Z]*i(?=[\s.''\\])|--in-place)|(?:"command":"|[;&|(]\s*|\\n\s*|\b(?:do|then)\s+)(?:cp|mv)\s+[^;&|]*\s(?!(?:\\")?(?:\$\{?TMPDIR|/tmp/|/dev/|/private/tmp/e-\w+/tmp/))(?:[^\s;&|\\"]|\\")+\s*(?:[;&|"]|\\n)|(?:"command":"|[;&|(]\s*|\\n\s*|\b(?:do|then)\s+)(?:rm|touch|mkdir|truncate)\s+(?:-\S+\s+)*(?!-|(?:\\")?(?:\$\{?TMPDIR|/tmp/|/dev/|/private/tmp/e-\w+/tmp/))(?:[^\s;&|\\"]|\\")+|(?:\b|\\[nt])git\s+(?:apply|mv|rm)\b|(?:\b|\\[nt])open\([^)]*,\s*(?:mode=)?(?:''|\\")(?:[wax]|r\+)|\.write_(?:text|bytes)\(|horreo_manifest\.py(?:\\")?\s+(?:add-addon|stamp)(?!\s+(?:--help|-h))'
min: 0
max: 0
---
