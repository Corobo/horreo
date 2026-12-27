package io.github.corobo.shop.inventory.features.reservestock;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JsonPointer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class OrderPlacedV1Test {

    private static final String COMPLETE = """
            {"orderId": "7f1c0c3e-56a5-4b8e-9a3c-1b2d3e4f5a6b", "lines": [{"sku": "SKU-1", "quantity": 2}]}
            """;

    private final JsonMapper json = JsonMapper.builder().build();

    @ParameterizedTest
    @ValueSource(strings = {"/orderId", "/lines", "/lines/0/sku", "/lines/0/quantity"})
    void refusesAnEventWithoutAFieldThatTheContractRequires(String field) {
        assertThatThrownBy(() -> json.treeToValue(without(field), OrderPlacedV1.class))
                .isInstanceOf(MismatchedInputException.class)
                .hasMessageContaining(JsonPointer.compile(field).last().getMatchingProperty());
    }

    private JsonNode without(String field) {
        var event = json.readTree(COMPLETE);
        var path = JsonPointer.compile(field);
        ((ObjectNode) event.at(path.head())).remove(path.last().getMatchingProperty());
        return event;
    }
}
