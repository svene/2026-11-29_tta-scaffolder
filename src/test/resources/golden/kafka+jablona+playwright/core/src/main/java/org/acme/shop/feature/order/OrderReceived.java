package org.acme.shop.feature.order;

/**
 * The CDI event {@link OrderHandler#receive} fires once the kitchen has received an order, with the order's id. Lets
 * adapters react (e.g. push an update to the browser) without core knowing about them.
 */
public record OrderReceived(long id) {
}
