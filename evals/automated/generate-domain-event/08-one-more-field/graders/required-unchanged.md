---
type: regex
target: { source: file, path: src/main/resources/asyncapi.yaml }
pattern: '\n    orderCancelledV1:\n(?: {6}[^\n]*\n)*? {6}required: \[orderId, reason, cancelledAt\]\n'
---
