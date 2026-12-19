---
type: regex
target: { source: file, path: src/main/resources/application.yaml }
pattern: 'url: \$\{OTLP_ENDPOINT:http://localhost:4318\}/v1/metrics'
---
