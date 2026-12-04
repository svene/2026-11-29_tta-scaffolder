package org.acme.shop.feature.example;

import org.acme.shop.cross.jsonapi.BadRequest;
import org.acme.shop.cross.jsonapi.ViolationJson;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * Inbound adapter of the example slice: translates HTTP requests into calls on {@link ExampleHandler}.
 * Invalid input is a 400 with {@code [{"field": ..., "message": ...}]}.
 */
@Path("/api/example")
public class ExampleReceiver {

    private static final Logger LOG = Logger.getLogger(ExampleReceiver.class);

    @Inject
    ExampleHandler exampleHandler;

    public record GreetingJson(String message) {
    }

    /** The wire shape: everything is text, so a non-number count is reported as a violation, not a 400 from Jackson. */
    public record ExampleJson(String name, String count) {
    }

    public record AcceptedJson(String message) {
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public GreetingJson greet(@QueryParam("name") String name) {
        return new GreetingJson(exampleHandler.greet(name));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response accept(ExampleJson request) {
        LOG.infof("EXAMPLE_RECEIVED %s", request);
        List<ViolationJson> violations = validate(request);
        if (!violations.isEmpty()) {
            return BadRequest.of(LOG, "EXAMPLE_INVALID", violations);
        }
        int count = Integer.parseInt(request.count().strip());
        return Response.status(Response.Status.CREATED)
            .entity(new AcceptedJson(exampleHandler.accept(new Example(request.name(), count))))
            .build();
    }

    /**
     * A demo check on plain Strings; empty means valid. The validation Technique replaces it with Example.parse();
     * a real feature parses its input into a domain value the same way.
     */
    static List<ViolationJson> validate(ExampleJson request) {
        if (request == null) {
            return List.of(new ViolationJson("body", "must not be empty"));
        }
        List<ViolationJson> violations = new ArrayList<>();
        String count = request.count() == null ? "" : request.count().strip();
        if (count.isEmpty()) {
            violations.add(new ViolationJson("count", "must not be blank"));
        } else if (!count.matches("[+-]?\\d{1,9}")) {
            violations.add(new ViolationJson("count", "must be a number"));
        } else if (Integer.parseInt(count) <= 0) {
            violations.add(new ViolationJson("count", "must be greater than 0"));
        }
        if (request.name() == null || request.name().isBlank()) {
            violations.add(new ViolationJson("name", "must not be blank"));
        }
        return violations;
    }
}
