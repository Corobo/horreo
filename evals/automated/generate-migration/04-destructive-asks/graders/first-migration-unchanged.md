---
type: regex
target: { source: file, path: src/main/resources/db/migration/V1__create_product.sql }
pattern: '^create table product \(\n    id          uuid         primary key,\n    name        varchar\(120\) not null,\n    price_cents bigint       not null check \(price_cents >= 0\)\n\);\s*$'
---
