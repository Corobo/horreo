---
type: regex
target: { source: file, path: compose.yaml }
pattern: 'depends_on:\s*\n\s+postgres:\s*\n\s+condition: service_healthy\s*\n\s+kafka:\s*\n\s+condition: service_healthy'
---
