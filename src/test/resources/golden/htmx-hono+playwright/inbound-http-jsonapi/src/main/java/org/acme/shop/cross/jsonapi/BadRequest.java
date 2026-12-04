package org.acme.shop.cross.jsonapi;

import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.List;

/** The invalid branch of every receiver of the JSON API: logs the event at WARN, then answers 400 with the violations. */
public final class BadRequest {

    private BadRequest() {
    }

    /**
     * @param log   the receiver's logger, so the log line keeps the receiver's category
     * @param event the receiver's {@code <OP>_INVALID} event, e.g. {@code RESERVATION_INVALID}
     */
    public static Response of(Logger log, String event, List<ViolationJson> violations) {
        log.warnf("%s %s", event, violations);
        return Response.status(Response.Status.BAD_REQUEST).entity(violations).build();
    }
}
