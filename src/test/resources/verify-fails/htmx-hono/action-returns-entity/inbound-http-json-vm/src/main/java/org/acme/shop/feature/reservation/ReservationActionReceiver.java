package org.acme.shop.feature.reservation;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.app.UiRouteName;
import org.acme.shop.cross.htmlrender.infra.HtmxHeaders;
import org.acme.shop.cross.htmlrender.infra.UiResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The reservation slice's mutations, for the htmx UI: the same use case as ReservationReceiver (JSON, for other clients),
 * here fed by a form. A success is 204 plus an HX-Trigger event the affected components re-fetch on; invalid input is
 * a 400 whose {route, vm} envelope re-renders the form with the submitted values and their errors.
 */
@Path("/reservations")
public class ReservationActionReceiver {

	private static final Logger LOG = Logger.getLogger(ReservationActionReceiver.class);

	@Inject
	ReservationHandler reservationHandler;

	@POST
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	@Produces(MediaType.APPLICATION_JSON)
	public Response accept(@FormParam("name") String name, @FormParam("persons") String persons) {
		LOG.infof("RESERVATION_FORM_RECEIVED name=%s persons=%s", name, persons);
		Map<String, String> errors = validate(name, persons);
		if (!errors.isEmpty()) {
			LOG.warnf("RESERVATION_FORM_INVALID %s", errors);
			var form = new ReservationFormVM(name == null ? "" : name, persons == null ? "" : persons, errors);
			return Response.status(Response.Status.BAD_REQUEST)
				.entity(new UiResponse(UiRouteName.ReservationForm, form))
				.build();
		}
		reservationHandler.accept(new Reservation(name, Integer.parseInt(persons.strip())));
		return Response.noContent()
			.header(HtmxHeaders.HX_TRIGGER, UiEventName.ReservationAccepted.name())
			.build();
	}

	@GET
	@Path("count")
	@Produces(MediaType.TEXT_PLAIN)
	public String count() {
		return "0";
	}

	/**
	 * A demo check on plain Strings, the same rules as ReservationReceiver.validate; empty means valid. The validation
	 * Technique replaces it with Reservation.parse(); a real feature's form parses its input into a domain value the same way.
	 */
	static Map<String, String> validate(String name, String persons) {
		Map<String, String> errors = new LinkedHashMap<>();
		if (name == null || name.isBlank()) {
			errors.put("name", "must not be blank");
		}
		String text = persons == null ? "" : persons.strip();
		if (text.isEmpty()) {
			errors.put("persons", "must not be blank");
		} else if (!text.matches("[+-]?\\d{1,9}")) {
			errors.put("persons", "must be a number");
		} else if (Integer.parseInt(text) <= 0) {
			errors.put("persons", "must be greater than 0");
		}
		return errors;
	}
}
