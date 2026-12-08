package org.acme.shop.feature.reservation;

import jakarta.ws.rs.core.Response;

/** Planted: a problem response built by hand, with a status that is neither BAD_REQUEST nor CONFLICT. */
final class ReservationProblem {

    private ReservationProblem() {
    }

    static Response gone() {
        return Response.status(Response.Status.GONE).type("application/problem+json").entity("{}").build();
    }
}
