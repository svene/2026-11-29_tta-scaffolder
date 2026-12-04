package org.acme.shop.feature.reservation;

import org.acme.shop.cross.jsonapi.BadRequest;
import org.acme.shop.cross.jsonapi.ViolationJson;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * Inbound adapter of the reservation slice: translates HTTP requests into calls on {@link ReservationHandler}.
 * Invalid input is a 400 with {@code [{"field": ..., "message": ...}]}.
 */
@Path("/api/reservations")
public class ReservationReceiver {

    private static final Logger LOG = Logger.getLogger(ReservationReceiver.class);

    @Inject
    ReservationHandler reservationHandler;

    /** The wire shape: everything is text, so a non-number persons value is reported as a violation, not a 400 from Jackson. */
    public record ReservationJson(String name, String persons) {
    }

    public record AcceptedJson(String message) {
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response accept(ReservationJson request) {
        LOG.infof("RESERVATION_RECEIVED %s", request);
        List<ViolationJson> violations = validate(request);
        if (!violations.isEmpty()) {
            return BadRequest.of(LOG, "RESERVATION_INVALID", violations);
        }
        int persons = Integer.parseInt(request.persons().strip());
        return Response.status(Response.Status.CREATED)
            .entity(new AcceptedJson(reservationHandler.accept(new Reservation(request.name(), persons))))
            .build();
    }

    /**
     * A demo check on plain Strings; empty means valid. The validation Technique replaces it with Reservation.parse();
     * a real feature parses its input into a domain value the same way.
     */
    static List<ViolationJson> validate(ReservationJson request) {
        if (request == null) {
            return List.of(new ViolationJson("body", "must not be empty"));
        }
        List<ViolationJson> violations = new ArrayList<>();
        if (request.name() == null || request.name().isBlank()) {
            violations.add(new ViolationJson("name", "must not be blank"));
        }
        String persons = request.persons() == null ? "" : request.persons().strip();
        if (persons.isEmpty()) {
            violations.add(new ViolationJson("persons", "must not be blank"));
        } else if (!persons.matches("[+-]?\\d{1,9}")) {
            violations.add(new ViolationJson("persons", "must be a number"));
        } else if (Integer.parseInt(persons) <= 0) {
            violations.add(new ViolationJson("persons", "must be greater than 0"));
        }
        return violations;
    }
}
