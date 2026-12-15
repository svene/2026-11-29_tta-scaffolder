package org.acme.shop.feature.order;

import java.util.List;

/** View model of the TableOrderList route: one table's orders, oldest first. */
public record TableOrderListVM(int table, List<OrderLineVM> items) {

	static TableOrderListVM of(int table, List<PlacedOrder> orders) {
		return new TableOrderListVM(table, orders.stream().map(OrderLineVM::of).toList());
	}
}
