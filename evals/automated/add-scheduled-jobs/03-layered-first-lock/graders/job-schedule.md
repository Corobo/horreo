---
type: regex
target: { source: file, path: src/main/java/io/github/corobo/shop/catalog/scheduling/PurgeFreeProductsJob.java }
pattern: '@Scheduled\(cron\s*=\s*"\$\{jobs\.purge-free-products\.cron:0 0 3 \* \* \*\}",\s*zone\s*=\s*"UTC"\)'
---
