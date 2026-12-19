---
type: regex
target: { source: file, path: .github/workflows/ci.yml }
pattern: 'actions/checkout@v7[\s\S]*actions/setup-java@v6[\s\S]*java-version: 25[\s\S]*cache: maven[\s\S]*run: \./mvnw -B verify'
---
