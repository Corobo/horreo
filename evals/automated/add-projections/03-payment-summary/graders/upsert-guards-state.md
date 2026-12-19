---
type: regex
target: { source: file, path: src/main/java/io/github/corobo/shop/checkout/infrastructure/adapter/out/persistence/PaymentSummaryProjectionAdapter.java }
pattern: 'case\s+when\s+excluded\.last_event_at\s*>\s*payment_summary\.last_event_at[\s\S]*greatest\(payment_summary\.last_event_at,\s*excluded\.last_event_at\)'
flags: i
---
