package org.acme.shop.feature.order;

import java.util.List;

/** View model of the KitchenOrders route: every order of an occupied table, oldest first, with its table and status. */
public record KitchenOrdersVM(List<OrderLineVM> items) {

	static KitchenOrdersVM of(List<PlacedOrder> orders) {
		return new KitchenOrdersVM(orders.stream().map(OrderLineVM::of).toList());
	}
}
