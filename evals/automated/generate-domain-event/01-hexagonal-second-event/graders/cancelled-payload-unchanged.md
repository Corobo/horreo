---
type: regex
target: { source: file, path: src/main/java/io/github/corobo/shop/orders/infrastructure/adapter/out/messaging/OrderCancelledV1.java }
pattern: '^package io\.github\.corobo\.shop\.orders\.infrastructure\.adapter\.out\.messaging;\n\nimport io\.github\.corobo\.shop\.orders\.domain\.OrderCancelled;\nimport java\.time\.Instant;\nimport java\.util\.UUID;\n\n/\*\*\n \* Payload of \{@code io\.github\.corobo\.shop\.orders\.order-cancelled\.v1\}\.\n \*/\nrecord OrderCancelledV1\(UUID orderId, String reason, Instant cancelledAt\) \{\n\n    static OrderCancelledV1 from\(OrderCancelled event\) \{\n        return new OrderCancelledV1\(event\.orderId\(\)\.value\(\), event\.reason\(\)\.name\(\), event\.occurredAt\(\)\);\n    \}\n\}\s*$'
---
