---
type: regex
target: { source: file, path: src/main/resources/application.yaml }
pattern: 'audiences:\s*\n\s*-\s*[''\"]?\$\{AUTH_AUDIENCE:catalog-service\}'
---
