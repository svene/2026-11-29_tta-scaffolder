package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.generated.Msg;

/** One Message code per status: {@code sent} is on its way to the kitchen, {@code in_kitchen} has arrived there. */
final class OrderTexts {

	private OrderTexts() {
	}

	static String status(OrderLineVM line) {
		return line.status().equals("sent") ? Msg.orderStatusSent() : Msg.orderStatusInKitchen();
	}

	/** One line of a table's orders with its status, "2× Pizza in the kitchen". */
	static String line(OrderLineVM line) {
		return line.status().equals("sent")
			? Msg.orderListSent(Msg.item(line.item()), Msg.quantity(line.quantity()))
			: Msg.orderListInKitchen(Msg.item(line.item()), Msg.quantity(line.quantity()));
	}
}
