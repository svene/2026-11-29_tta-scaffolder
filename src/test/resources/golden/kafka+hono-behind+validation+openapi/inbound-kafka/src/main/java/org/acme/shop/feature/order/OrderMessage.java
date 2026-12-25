package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The wire shape of a message on topic "orders". Item and quantity are text, so a non-number quantity reaches
 * {@link Order#parse(String, String)} and is reported as a violation instead of failing deserialization.
 */
@RegisterForReflection
public record OrderMessage(long id, int table, String item, String quantity) {
}
