---
type: regex
target: { source: file, path: src/test/resources/config/application.yaml }
pattern: 'database:\s*\n(\s*#.*\n)*\s+replace:\s*none|spring\.test\.database\.replace:\s*none'
---
