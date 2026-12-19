---
type: regex
target: { source: file, path: src/main/java/io/github/corobo/shop/catalog/controller/ProductController.java }
pattern: '@PreAuthorize\("hasRole\(''catalog-manager''\)"\)\s+(?:@Override\s+)?public ResponseEntity<ProductResponse> changePrice\('
---
