package {{pkg}}.feature.example;

import {{pkg}}.cross.jsonapi.BadRequest;
import {{pkg}}.cross.jsonapi.ViolationJson;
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

{{^validation}}
import java.util.ArrayList;
{{/validation}}
import java.util.List;

/**
 * Inbound adapter of the example slice: translates HTTP requests into calls on {@link ExampleHandler}.
{{#validation}}
 * Untrusted input becomes an {@link Example} only through {@link Example#parse}; a violation is a 400 with
 * {@code [{"field": ..., "message": ...}]}, never an exception. No {@code @Valid} here: the domain value owns
 * its constraints.
{{/validation}}
{{^validation}}
 * Invalid input is a 400 with {@code [{"field": ..., "message": ...}]}.
{{/validation}}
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
        if (request == null) {
            return BadRequest.of(LOG, "EXAMPLE_INVALID", List.of(new ViolationJson("body", "must not be empty")));
        }
{{#validation}}
        return switch (Example.parse(request.name(), request.count())) {
            case Example example -> Response.status(Response.Status.CREATED)
                .entity(new AcceptedJson(exampleHandler.accept(example)))
                .build();
            case ParsedExample.Invalid invalid -> BadRequest.of(LOG, "EXAMPLE_INVALID", ViolationJson.of(invalid.violations()));
        };
{{/validation}}
{{^validation}}
        // A demo check on plain Strings. The validation skill, applied afterwards, replaces it with Example.parse();
        // a real feature parses its input into a domain value the same way.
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
        if (!violations.isEmpty()) {
            return BadRequest.of(LOG, "EXAMPLE_INVALID", violations);
        }
        return Response.status(Response.Status.CREATED)
            .entity(new AcceptedJson(exampleHandler.accept(new Example(request.name(), Integer.parseInt(count)))))
            .build();
{{/validation}}
    }
}
