---
type: regex
target: { source: file, path: src/main/java/io/github/corobo/shop/checkout/domain/DeliveryCommand.java }
pattern: 'public sealed interface DeliveryCommand\s+permits(?=[^{]*\bBookCourier\b)(?=[^{]*\bInsureParcel\b)(?=[^{]*\bCancelCourier\b)(?=[^{]*\bCancelPolicy\b)'
---
