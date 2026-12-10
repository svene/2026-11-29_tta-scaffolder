package org.acme.shop.feature.reservation;

import org.acme.shop.cross.jsonapi.JsonInputErrors;
import org.acme.shop.cross.jsonapi.ProblemResponse;
import org.acme.shop.cross.jsonapi.ReservationContract;
import org.acme.shop.cross.validation.FieldViolation;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * Inbound adapter of the reservation slice: translates HTTP requests into calls on {@link ReservationHandler}.
 * Invalid input is a 400 with problem details of the type {@code invalid-input}, built by {@link ProblemResponse}.
 * The path, verb and media types come from {@link ReservationContract}, generated from the spec.
 */
public class ReservationReceiver implements ReservationContract {

    private static final Logger LOG = Logger.getLogger(ReservationReceiver.class);

    @Inject
    ReservationHandler reservationHandler;

    @Override
    public Response accept(ReservationRequest request) {
        LOG.infof("RESERVATION_RECEIVED %s", request);
        List<FieldViolation> violations = validate(request);
        if (!violations.isEmpty()) {
            return ProblemResponse.invalidInput(LOG, "RESERVATION_INVALID", violations);
        }
        int persons = Integer.parseInt(request.persons().strip());
        return Response.status(Response.Status.CREATED)
            .entity(new ReservationAcceptance(reservationHandler.accept(new Reservation(request.name(), persons))))
            .build();
    }

    // Deserialization errors: the body never reached this class's methods. Not validation. Declared inside the class,
    // so they apply to it only.
    @ServerExceptionMapper
    public Response mapMismatchedInput(MismatchedInputException e) {
        return ProblemResponse.invalidInput(LOG, "JSON_UNREADABLE", JsonInputErrors.of(e));
    }

    @ServerExceptionMapper
    public Response mapWebApplicationException(WebApplicationException e) {
        return JsonInputErrors.of(e)
            .map(violations -> ProblemResponse.invalidInput(LOG, "JSON_UNREADABLE", violations))
            .orElseGet(() -> ProblemResponse.aboutBlank(e.getResponse().getStatusInfo()));
    }

    /**
     * A demo check on plain Strings; empty means valid. The validation Technique replaces it with Reservation.parse();
     * a real feature parses its input into a domain value the same way.
     */
    static List<FieldViolation> validate(ReservationRequest request) {
        if (request == null) {
            return List.of(new FieldViolation(List.of(), "must not be empty"));
        }
        List<FieldViolation> violations = new ArrayList<>();
        if (request.name() == null || request.name().isBlank()) {
            violations.add(new FieldViolation(List.of("name"), "must not be blank"));
        }
        String persons = request.persons() == null ? "" : request.persons().strip();
        if (persons.isEmpty()) {
            violations.add(new FieldViolation(List.of("persons"), "must not be blank"));
        } else if (!persons.matches("[+-]?\\d{1,9}")) {
            violations.add(new FieldViolation(List.of("persons"), "must be a number"));
        } else if (Integer.parseInt(persons) <= 0) {
            violations.add(new FieldViolation(List.of("persons"), "must be greater than 0"));
        }
        return violations;
    }
}
