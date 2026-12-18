---
type: regex
target: { source: file, path: src/main/java/io/github/corobo/shop/orders/domain/Refund.java }
pattern: 'import (jakarta\.persistence|org\.springframework)'
match: not_contains
---
