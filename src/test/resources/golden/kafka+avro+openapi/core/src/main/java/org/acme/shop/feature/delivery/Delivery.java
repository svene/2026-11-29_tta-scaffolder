package org.acme.shop.feature.delivery;

/**
 * The delivery slice's domain value: a supplier delivers a quantity of one product. What {@link DeliveryHandler#receive}
 * takes instead of the Wire type DeliveryNotification, which stays in inbound-kafka. With the validation Technique, it
 * gets constraints on its components and a {@code parse()}.
 */
public record Delivery(String productName, int quantity) {
}
