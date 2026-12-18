package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * One order: its table, how many of what, and its status as the views show it, {@code sent} (on its way through
 * Kafka) or {@code in the kitchen}.
 */
@RegisterForReflection
public record OrderLineVM(long id, int table, int quantity, String item, String status) {

	static OrderLineVM of(PlacedOrder order) {
		String status = switch (order.status()) {
			case SENT -> "sent";
			case IN_KITCHEN -> "in the kitchen";
		};
		return new OrderLineVM(order.id(), order.table(), order.quantity(), order.item(), status);
	}
}
