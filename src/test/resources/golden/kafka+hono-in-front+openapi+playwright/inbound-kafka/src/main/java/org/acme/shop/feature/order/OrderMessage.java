package org.acme.shop.feature.order;

/** The wire shape of a message on topic "orders". */
public record OrderMessage(String item, int quantity) {
}
