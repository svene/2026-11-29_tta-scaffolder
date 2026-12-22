package org.acme.shop.feature.order;

/** The wire shape of a message on topic "orders": an order placed at a table, published by OrderPublishService. */
public record OrderMessage(long id, int table, String item, int quantity) {
}
