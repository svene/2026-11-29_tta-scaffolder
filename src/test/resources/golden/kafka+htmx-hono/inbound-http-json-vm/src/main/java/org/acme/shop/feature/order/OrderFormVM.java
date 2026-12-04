package org.acme.shop.feature.order;

import java.util.Map;

/**
 * View model of the OrderForm route: the entered values as text (so an invalid quantity is shown back as typed), and an
 * error message per invalid field (keyed by the field name, which the template types as a key of this view model).
 */
public record OrderFormVM(String item, String quantity, Map<String, String> errors) {

	public static OrderFormVM empty() {
		return new OrderFormVM("", "", Map.of());
	}
}
