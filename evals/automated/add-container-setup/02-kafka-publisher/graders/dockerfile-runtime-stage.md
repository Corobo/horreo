---
type: regex
target: { source: file, path: Dockerfile }
pattern: 'FROM eclipse-temurin:[\w.]+-jre-alpine\s*\n[\s\S]*USER app[\s\S]*ENTRYPOINT \["java", "org\.springframework\.boot\.loader\.launch\.JarLauncher"\]'
---
