package io.github.corobo.shop.checkout.infrastructure.adapter.in.messaging;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.UUID;

/**
 * The part of each event the fulfilment listener reads: the checkout it is about. The placed checkout and every reply
 * of the inventory and payment services carry it as {@code checkoutId}; their other fields are ignored.
 */
record CheckoutReferenceV1(@JsonSetter(nulls = Nulls.FAIL) UUID checkoutId) {
}
