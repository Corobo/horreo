package io.github.corobo.shop.checkout.infrastructure.adapter.in.rest;

import org.springframework.boot.jackson.JacksonComponent;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.jdk.StringDeserializer;

/**
 * Refuses a text with the character U+0000, which PostgreSQL cannot store or compare: the request is answered 400.
 */
class RequestText {

    private static final String REASON = "A text cannot contain the character U+0000";

    /** In a request body. */
    @JacksonComponent
    static class InBody extends StringDeserializer {

        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) {
            var text = super.deserialize(parser, context);
            return text != null && text.indexOf('\0') >= 0 ? context.reportInputMismatch(this, REASON) : text;
        }
    }

    /** In a query parameter or a header. */
    @Component
    static class InParameter implements Converter<String, String> {

        @Override
        public String convert(String text) {
            if (text.indexOf('\0') >= 0) {
                throw new IllegalArgumentException(REASON);
            }
            return text;
        }
    }
}
