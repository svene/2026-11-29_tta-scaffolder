package org.acme.shop.feature.reservation;

import jakarta.ws.rs.core.Response;

/** Planted: a 400 built by hand instead of through ProblemResponse.invalidInput. */
final class ReservationRejection {

    private ReservationRejection() {
    }

    static Response tooLate() {
        return Response.status(Response.Status.BAD_REQUEST).entity("too late").build();
    }
}
