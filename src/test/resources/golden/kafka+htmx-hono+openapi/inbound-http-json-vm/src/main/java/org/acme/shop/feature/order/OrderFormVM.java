package org.acme.shop.feature.order;

import java.util.Map;

/**
 * View model of the OrderForm route: the Field constraints, input attributes per field name, which the template spreads
 * onto each input with {@code attrs(...)} so the browser blocks what it can before a request is sent. Nothing else: a
 * rejected submit keeps the form as typed, and the form-problems extension shows the server's violations on its
 * fields. Here they mirror OrderActionReceiver.validate by hand; the validation Technique reads them from the domain
 * value's constraints (FieldConstraints.of).
 */
public record OrderFormVM(Map<String, Map<String, String>> constraints) {

	public static final OrderFormVM EMPTY = new OrderFormVM(Map.of(
		"item", Map.of("required", ""),
		"quantity", Map.of("type", "number", "inputmode", "numeric", "step", "1", "min", "1")));
}
