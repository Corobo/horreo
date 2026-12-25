---
type: regex
target: { source: file, path: src/main/java/io/github/corobo/shop/orders/application/usecase/GetOrderService.java }
pattern: '^package io\.github\.corobo\.shop\.orders\.application\.usecase;\n\nimport io\.github\.corobo\.shop\.orders\.application\.port\.in\.GetOrderUseCase;\nimport io\.github\.corobo\.shop\.orders\.application\.port\.out\.OrderRepository;\nimport io\.github\.corobo\.shop\.orders\.domain\.Order;\nimport io\.github\.corobo\.shop\.orders\.domain\.OrderId;\nimport io\.github\.corobo\.shop\.orders\.domain\.OrderNotFoundException;\n\npublic class GetOrderService implements GetOrderUseCase \{\n\n    private final OrderRepository orders;\n\n    public GetOrderService\(OrderRepository orders\) \{\n        this\.orders = orders;\n    \}\n\n    @Override\n    public Order get\(OrderId id\) \{\n        return orders\.findById\(id\)\.orElseThrow\(\(\) -> new OrderNotFoundException\(id\)\);\n    \}\n\}\s*$'
---
