---
type: regex
target: { source: file, path: Dockerfile }
pattern: 'FROM eclipse-temurin:[\w.]+-jdk-alpine AS build[\s\S]*\./mvnw -B -q package -DskipTests'
---
