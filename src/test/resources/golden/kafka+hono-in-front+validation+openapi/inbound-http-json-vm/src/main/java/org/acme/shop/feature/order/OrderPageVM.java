package org.acme.shop.feature.order;

/** View model of the OrderPage route: the order section, composed of its two components' view models. */
public record OrderPageVM(OrderListVM list, OrderFormVM form) {
}
