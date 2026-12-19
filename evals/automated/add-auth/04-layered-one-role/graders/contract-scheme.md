---
type: regex
target: { source: file, path: src/main/resources/openapi.yaml }
pattern: 'securitySchemes:\s*\n\s+bearerAuth:\s*\n\s+type: http\s*\n\s+scheme: bearer'
---
