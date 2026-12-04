package org.acme.shop.feature.example;

import java.util.Map;

/**
 * View model of the ExampleForm route: the entered values as text (so an invalid count is shown back as typed), and
 * an error message per invalid field (keyed by the field name, which the template types as a key of this view model).
 */
public record ExampleFormVM(String name, String count, Map<String, String> errors) {

	public static ExampleFormVM empty() {
		return new ExampleFormVM("", "", Map.of());
	}
}
