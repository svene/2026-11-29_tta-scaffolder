package org.acme.shop.feature.order;

import java.util.List;

/** View model of the OrderList route: every order received from Kafka, oldest first. */
public record OrderListVM(List<OrderListItemVM> items) {

	static OrderListVM of(List<Order> orders) {
		return new OrderListVM(orders.stream().map(o -> new OrderListItemVM(o.item(), o.quantity())).toList());
	}
}
