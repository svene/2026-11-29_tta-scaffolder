package org.acme.shop.feature.reservation;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.HtmxHeaders;
import org.acme.shop.cross.problem.ProblemResponse;
import org.acme.shop.cross.validation.FieldViolation;
import org.acme.shop.cross.htmlrender.app.ReservationActionContract;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * The reservation slice's mutations, for the htmx UI: the same use case as ReservationReceiver (JSON, for other clients),
 * here fed by a form. A success is 204 plus an HX-Trigger event the affected components re-fetch on. Invalid input is
 * a 400 with problem details of the type {@code invalid-input} from {@link ProblemResponse}; the browser's
 * form-problems extension shows each violation on its field, and nothing is swapped. A Business rule would answer its
 * own problem type, a 409, the same way.
 * Path, verb, form fields and the HX-Trigger event come from ReservationActionContract, generated from
 * inbound-http-json-vm.yaml. The Contract produces only problem details, so the browser's Accept for an Action
 * allows them (ui-hono's error-rules).
 */
public class ReservationActionReceiver implements ReservationActionContract {

	private static final Logger LOG = Logger.getLogger(ReservationActionReceiver.class);

	@Inject
	ReservationHandler reservationHandler;

	@Override
	public Response accept(String name, String persons) {
		LOG.infof("RESERVATION_FORM_RECEIVED name=%s persons=%s", name, persons);
		List<FieldViolation> violations = validate(name, persons);
		if (!violations.isEmpty()) {
			return ProblemResponse.invalidInput(LOG, "RESERVATION_FORM_INVALID", violations);
		}
		reservationHandler.accept(new Reservation(name, Integer.parseInt(persons.strip())));
		return Response.noContent()
			.header(HtmxHeaders.HX_TRIGGER, UiEventName.ReservationAccepted.name())
			.build();
	}

	/**
	 * A demo check on plain Strings, the same rules as ReservationReceiver.validate; empty means valid. The validation
	 * Technique replaces it with Reservation.parse(); a real feature's form parses its input into a domain value the same way.
	 */
	static List<FieldViolation> validate(String name, String persons) {
		List<FieldViolation> violations = new ArrayList<>();
		if (name == null || name.isBlank()) {
			violations.add(new FieldViolation(List.of("name"), "must not be blank"));
		}
		String text = persons == null ? "" : persons.strip();
		if (text.isEmpty()) {
			violations.add(new FieldViolation(List.of("persons"), "must not be blank"));
		} else if (!text.matches("[+-]?\\d{1,9}")) {
			violations.add(new FieldViolation(List.of("persons"), "must be a number"));
		} else if (Integer.parseInt(text) <= 0) {
			violations.add(new FieldViolation(List.of("persons"), "must be greater than 0"));
		}
		return violations;
	}
}
