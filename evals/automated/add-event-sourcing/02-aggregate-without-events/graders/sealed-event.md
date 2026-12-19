---
type: regex
target: { source: file, path: src/main/java/io/github/corobo/shop/shipping/domain/ShipmentEvent.java }
pattern: 'public sealed interface ShipmentEvent\b[\s\S]*permits ShipmentPrepared'
---
