package org.acme.shop.feature.reservation;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

/** Planted: reads a request body, but an unreadable one gets Quarkus's own answer instead of problem details. */
@RunOnVirtualThread
@Path("/api/echo")
public class EchoReceiver {

    @POST
    public String echo(String body) {
        return body;
    }
}
