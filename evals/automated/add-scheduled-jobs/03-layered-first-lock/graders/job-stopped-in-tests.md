---
type: regex
target: { source: file, path: src/test/resources/config/application.yaml }
pattern: 'jobs:[\s\S]*purge-free-products:\s*\n\s+cron:\s*"-"'
---
