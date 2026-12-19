---
type: regex
target: { source: file, path: src/main/resources/application.yaml }
pattern: 'issuer-uri:\s*\$\{AUTH_ISSUER_URI:http://localhost:8180/realms/catalog-service\}'
---
