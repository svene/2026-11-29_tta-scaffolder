package org.acme.shop.feature.reservation;

import java.util.Map;

/**
 * View model of the ReservationForm route: the entered values as text (so an invalid persons value is shown back as typed), and
 * an error message per invalid field (keyed by the field name, which the template types as a key of this view model).
 */
public record ReservationFormVM(String name, String persons, Map<String, String> errors) {

	public static ReservationFormVM empty() {
		return new ReservationFormVM("", "", Map.of());
	}
}
