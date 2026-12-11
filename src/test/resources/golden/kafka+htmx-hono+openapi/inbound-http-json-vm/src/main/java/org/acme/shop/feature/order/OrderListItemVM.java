package org.acme.shop.feature.order;

/** One order the kitchen received, in the OrderList route. */
public record OrderListItemVM(String item, int quantity) {
}
