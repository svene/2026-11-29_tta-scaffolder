package org.acme.shop.cross.problem;

import org.acme.shop.cross.jsonapi.ProblemDetail;
import org.acme.shop.cross.jsonapi.ProblemResponse;
import jakarta.ws.rs.NotAllowedException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.net.URI;
import java.util.Map;

/**
 * The errors no Receiver method sees, for every resource of the application: an unknown path ({@code 404}), a wrong
 * method ({@code 405}) and anything else thrown ({@code 500}). A JSON caller, one whose {@code Accept} header names
 * {@code application/json} or {@code application/problem+json}, gets {@link ProblemDetail problem details} of the
 * type {@code about:blank}; any other caller (a browser asking for HTML, say) gets the response it got before. A
 * mapper declared inside a resource class, such as a receiver's unreadable-body mappers, takes precedence.
 */
public class GlobalProblemMappers {

    private static final Logger LOG = Logger.getLogger(GlobalProblemMappers.class);

    @ServerExceptionMapper
    public Response mapNotFound(NotFoundException e, HttpHeaders headers) {
        return jsonCaller(headers) ? aboutBlank(Response.Status.NOT_FOUND) : e.getResponse();
    }

    @ServerExceptionMapper
    public Response mapNotAllowed(NotAllowedException e, HttpHeaders headers) {
        return jsonCaller(headers) ? aboutBlank(Response.Status.METHOD_NOT_ALLOWED) : e.getResponse();
    }

    /** Logs the exception; the body never contains it. A client error thrown elsewhere keeps its own response. */
    @ServerExceptionMapper
    public Response mapServerError(Throwable e, HttpHeaders headers) {
        if (e instanceof WebApplicationException w && w.getResponse().getStatus() < 500) {
            return w.getResponse();
        }
        LOG.error("SERVER_ERROR", e);
        return jsonCaller(headers) ? aboutBlank(Response.Status.INTERNAL_SERVER_ERROR) : Response.serverError().build();
    }

    /** A wildcard ({@code *}{@code /*}) does not count: it is what a browser sends next to {@code text/html}. */
    static boolean jsonCaller(HttpHeaders headers) {
        return headers.getAcceptableMediaTypes().stream().anyMatch(type -> !type.isWildcardSubtype()
            && type.getType().equals("application")
            && (type.getSubtype().equals("json") || type.getSubtype().equals("problem+json")));
    }

    private static Response aboutBlank(Response.Status status) {
        ProblemDetail body = new ProblemDetail(URI.create("about:blank"), status.getReasonPhrase(),
            status.getStatusCode(), null, null, Map.of());
        return Response.status(status).type(MediaType.valueOf(ProblemResponse.MEDIA_TYPE)).entity(body).build();
    }
}
