package io.github.corobo.shop.checkout.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An amount of money in the minor units of its currency (cents for EUR), never negative. The currency is an ISO 4217
 * code: three upper-case letters.
 */
public record Money(long amountMinor, String currency) {

    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");

    public Money {
        Objects.requireNonNull(currency, "currency");
        if (amountMinor < 0) {
            throw new IllegalArgumentException("An amount of money is not negative");
        }
        if (!CURRENCY.matcher(currency).matches()) {
            throw new IllegalArgumentException("A currency is an ISO 4217 code of three upper-case letters");
        }
    }
}
