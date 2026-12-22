---
type: regex
target: { source: file, path: src/main/resources/asyncapi.yaml }
pattern: '(?=[\s\S]*book-courier\.v1)(?=[\s\S]*cancel-courier\.v1)(?=[\s\S]*cancel-policy\.v1)(?=[\s\S]*insure-parcel\.v1)(?=[\s\S]*parcel-refused\.v1)'
---
