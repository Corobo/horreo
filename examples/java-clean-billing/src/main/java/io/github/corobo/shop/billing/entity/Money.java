package io.github.corobo.shop.billing.entity;

import java.util.Currency;

/**
 * An amount of money in minor units of a currency: the amount is above zero and the currency is an ISO 4217 code.
 */
public record Money(long amount, String currency) {

    public Money {
        if (amount <= 0) {
            throw new IllegalArgumentException("An amount of money is above zero");
        }
        if (currency == null || !isIsoCode(currency)) {
            throw new IllegalArgumentException("A currency is an ISO 4217 code, such as EUR");
        }
    }

    private static boolean isIsoCode(String code) {
        try {
            return Currency.getInstance(code).getCurrencyCode().equals(code);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
