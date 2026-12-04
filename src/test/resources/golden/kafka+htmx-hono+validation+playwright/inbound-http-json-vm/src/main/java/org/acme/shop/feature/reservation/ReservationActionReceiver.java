package org.acme.shop.feature.reservation;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.app.UiRouteName;
import org.acme.shop.cross.htmlrender.infra.FormErrors;
import org.acme.shop.cross.htmlrender.infra.HtmxHeaders;
import org.acme.shop.cross.htmlrender.infra.UiResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.Map;

/**
 * The reservation slice's mutations, for the htmx UI: the same use case as ReservationReceiver (JSON, for other clients),
 * here fed by a form. The form's text becomes a {@link Reservation} only through {@link Reservation#parse(String, String)}.
 * A success is 204 plus an HX-Trigger event the affected components re-fetch on; invalid input is a 400 whose
 * {route, vm} envelope re-renders the form with the submitted values and their errors.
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
		return switch (Reservation.parse(name, persons)) {
			case Reservation reservation -> {
				reservationHandler.accept(reservation);
				yield Response.noContent()
					.header(HtmxHeaders.HX_TRIGGER, UiEventName.ReservationAccepted.name())
					.build();
			}
			case ParsedReservation.Invalid invalid -> {
				Map<String, String> errors = FormErrors.of(invalid.violations());
				LOG.warnf("RESERVATION_FORM_INVALID %s", errors);
				var form = new ReservationFormVM(name == null ? "" : name, persons == null ? "" : persons, errors);
				yield Response.status(Response.Status.BAD_REQUEST)
					.entity(new UiResponse(UiRouteName.ReservationForm, form))
					.build();
			}
		};
	}
}
