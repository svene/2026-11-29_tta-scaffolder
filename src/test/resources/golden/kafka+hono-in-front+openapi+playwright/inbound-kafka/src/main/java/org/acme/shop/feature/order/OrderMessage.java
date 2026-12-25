package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;

/** The wire shape of a message on topic "orders": an order placed at a table, published by OrderPublishService. */
@RegisterForReflection
public record OrderMessage(long id, int table, String item, int quantity) {
}
