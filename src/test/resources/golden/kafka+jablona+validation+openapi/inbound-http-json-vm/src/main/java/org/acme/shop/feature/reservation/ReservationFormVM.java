package org.acme.shop.feature.reservation;

import io.github.svene.tta.validation.MessageCode;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.FieldConstraints;

import java.util.Map;

/**
 * View model of the ReservationForm route: the Field constraints, input attributes per field name, which the template
 * spreads onto each input with {@code attrs(...)} so the browser blocks what it can before a request is sent. Nothing
 * else: a rejected submit keeps the form as typed, and the form-problems extension shows the server's violations on
 * its fields. They are read from the constraints of {@link Reservation}, so the form and {@code parse()} cannot drift.
 * So are the {@code messages}: per field, the Message code of each validity state the browser can find it in, as data
 * in no language, so they are built once too.
 */
@RegisterForReflection
public record ReservationFormVM(Map<String, Map<String, String>> constraints,
	Map<String, Map<String, MessageCode>> messages) {

	public static final ReservationFormVM EMPTY = new ReservationFormVM(
		FieldConstraints.of(Reservation.class), FieldConstraints.messages(Reservation.class));
}
