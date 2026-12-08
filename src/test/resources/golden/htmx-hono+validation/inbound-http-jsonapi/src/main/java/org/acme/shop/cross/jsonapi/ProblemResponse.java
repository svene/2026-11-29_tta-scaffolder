package org.acme.shop.cross.jsonapi;

import org.acme.shop.cross.validation.FieldViolation;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.ConfigProvider;
import org.jboss.logging.Logger;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The error branch of every receiver of the JSON API: logs the event at WARN on the receiver's logger, then answers
 * {@link ProblemDetail problem details} with the type's status. The only class of this module that builds an error
 * response.
 */
public final class ProblemResponse {

    public static final String MEDIA_TYPE = "application/problem+json";

    private static final Comparator<ProblemDetail.Error> ORDER =
        Comparator.comparing(ProblemDetail.Error::pointer).thenComparing(ProblemDetail.Error::detail);

    private ProblemResponse() {
    }

    /**
     * A 400 of the type {@code invalid-input}, one {@code errors} entry per violation, sorted by pointer, then detail.
     *
     * @param log   the receiver's logger, so the log line keeps the receiver's category
     * @param event the receiver's {@code <OP>_INVALID} event, e.g. {@code RESERVATION_INVALID}
     */
    public static Response invalidInput(Logger log, String event, List<FieldViolation> violations) {
        List<ProblemDetail.Error> errors = violations.stream()
            .map(v -> new ProblemDetail.Error(v.message(), pointer(v.path())))
            .sorted(ORDER)
            .toList();
        return of(log, event, ProblemType.INVALID_INPUT, Map.of("errors", errors));
    }

    /**
     * A problem of one of the application's own types, e.g. a Business rule's 409 with the rule's data.
     *
     * @param extensions the type's own members, written at the top level of the body
     */
    public static Response of(Logger log, String event, ProblemType type, Map<String, Object> extensions) {
        log.warnf("%s %s", event, extensions);
        ProblemDetail body = new ProblemDetail(type.uri(baseUri()), type.title(), type.status(), null, null, extensions);
        return Response.status(type.status()).type(MEDIA_TYPE).entity(body).build();
    }

    /** A JSON Pointer in URI-fragment form: {@code #/persons}, {@code #/items/1/quantity}, {@code #} for the whole body. */
    static String pointer(List<String> path) {
        StringBuilder pointer = new StringBuilder("#");
        for (String node : path) {
            pointer.append('/').append(node.replace("~", "~0").replace("/", "~1"));
        }
        return pointer.toString();
    }

    private static String baseUri() {
        return ConfigProvider.getConfig().getValue("problem.base-uri", String.class);
    }
}
