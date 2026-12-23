package org.acme.shop.cross.htmlrender.infra;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.svene.jablona.Html;
import io.github.svene.tta.i18n.runtime.ProblemTexts;
import io.github.svene.tta.i18n.runtime.Texts;
import io.github.svene.tta.i18n.runtime.UserLanguage;
import io.github.svene.tta.http.ProblemResponse;
import org.acme.shop.cross.htmlrender.generated.Msg;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriBuilder;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.annotation.Annotation;

/**
 * Turns the envelopes of Component routes and Page URLs into HTML for a caller that asks for {@code text/html}; anybody
 * else gets the JSON. The Receivers know nothing of it.
 * <p>
 * An answer from 400 on, except 401 and 403, becomes a static error page on a page load; for htmx it stays problem
 * details, with their texts in the User's language. A template that fails is a 500, in the same two forms.
 */
@Singleton
public class HtmlRenderFilter {

    private static final Logger LOG = Logger.getLogger(HtmlRenderFilter.class);
    private static final String MARK = HtmlRenderFilter.class.getName();
    /** The path the browser asked for, for the log: a Page URL is forwarded. */
    private static final String ASKED = MARK + ".path";
    private static final MediaType TEXT_HTML = MediaType.TEXT_HTML_TYPE.withCharset("UTF-8");
    /** Not ProblemResponse.MEDIA_TYPE: javac copies the constant, and ArchitectureTest forbids naming the type here. */
    private static final MediaType PROBLEM = ProblemResponse.aboutBlank(Response.Status.NOT_FOUND).getMediaType();
    private static final Annotation[] NONE = {};

    private enum Mark {COMPONENT, PAGE}

    @Inject
    UiPageCatalog pages;

    @Inject
    HtmlRenderer renderer;

    @Inject
    ObjectMapper mapper;

    /** "Try again in a moment", with a reload link. */
    private final byte[] page5xx = resource("htmlrender/error-5xx.html");
    /** "Does not exist or cannot be shown", with a link to /: a reload would give the same answer. */
    private final byte[] page4xx = resource("htmlrender/error-4xx.html");

    /**
     * Before the match: sends a Page URL to {@link UiPageReceiver} and {@code /} to the default page, and asks the
     * Receiver for JSON where the caller wants HTML. An access rule on a Page URL
     * ({@code quarkus.http.auth.permission.*}) is checked before this, on the URL the browser asked for.
     */
    @ServerRequestFilter(preMatching = true)
    public Response mark(ContainerRequestContext request) {
        if (!request.getMethod().equals("GET") && !request.getMethod().equals("HEAD")) return null;
        String path = request.getUriInfo().getRequestUri().getPath();
        if (path.startsWith(UiPageReceiver.PATH)) return Response.status(Response.Status.NOT_FOUND).build();
        UiPageDefinition page = pages.all().stream().filter(p -> p.path().equals(path)).findFirst().orElse(null);
        if (page == null && path.equals("/")) {
            return Response.status(Response.Status.FOUND).header(HttpHeaders.LOCATION, pages.all().iterator().next().path()).build();
        }
        if (page != null) {
            request.setRequestUri(UriBuilder.fromUri(request.getUriInfo().getRequestUri())
                .replacePath(UiPageReceiver.PATH + page.name()).build());
        } else if (!path.startsWith("/uiroute/")) {
            return null;
        }
        if (asksForHtml(request)) {
            request.setProperty(MARK, page != null ? Mark.PAGE : Mark.COMPONENT);
            request.setProperty(ASKED, path);
            request.getHeaders().putSingle(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON);
        }
        return null;
    }

    /** Runs for every answer, a mapped exception's too. */
    @ServerResponseFilter
    public void render(ContainerRequestContext request, ContainerResponseContext response) {
        Mark mark = (Mark) request.getProperty(MARK);
        boolean htmx = "true".equals(request.getHeaderString("HX-Request"));
        int status = response.getStatus();
        if (mark != null) {
            vary(response, mark);
            if (status == 200) {
                renderEnvelope(request, response, htmx);
                return;
            }
            if (status < 400 || status == 401 || status == 403) return;
            if (!htmx) {
                answer(response, status, status < 500 ? page4xx : page5xx, TEXT_HTML);
                return;
            }
        }
        if (htmx && isProblem(response)) {
            answer(response, status, Texts.in(language(request), () -> ProblemTexts.withTexts(mapper.convertValue(response.getEntity(), new TypeReference<>() { }))), PROBLEM);
        }
    }

    private void renderEnvelope(ContainerRequestContext request, ContainerResponseContext response, boolean htmx) {
        // htmx's full: the target is the whole body (a Menu click, a history restore), so it needs the document.
        boolean fragment = htmx && !"full".equals(request.getHeaderString("HX-Request-Type"));
        try {
            Html html = Texts.in(language(request), () -> renderer.render(response.getEntity(), fragment));
            answer(response, 200, html.value(), TEXT_HTML);
            response.getHeaders().putSingle(HttpHeaders.CACHE_CONTROL, "private");
        } catch (RuntimeException e) {
            LOG.errorf(e, "RENDER_FAILED status=500 path=%s", request.getProperty(ASKED));
            Response.Status status = Response.Status.INTERNAL_SERVER_ERROR;
            if (htmx) {
                answer(response, status.getStatusCode(), ProblemResponse.aboutBlank(status).getEntity(), PROBLEM);
            } else {
                answer(response, status.getStatusCode(), page5xx, TEXT_HTML);
            }
        }
    }

    private static void answer(ContainerResponseContext response, int status, Object entity, MediaType type) {
        response.setStatus(status);
        response.setEntity(entity, NONE, type);
        response.getHeaders().putSingle(HttpHeaders.CONTENT_TYPE, type);
    }

    private static void vary(ContainerResponseContext response, Mark mark) {
        response.getHeaders().add(HttpHeaders.VARY, "Accept, Cookie, Accept-Language"
            + (mark == Mark.PAGE ? ", HX-Request, HX-Request-Type" : ""));
    }

    private static UserLanguage language(ContainerRequestContext request) {
        Cookie lang = request.getCookies().get("lang");
        return Msg.LANGUAGES.choose(lang == null ? null : lang.getValue(), request.getHeaderString(HttpHeaders.ACCEPT_LANGUAGE));
    }

    private static boolean isProblem(ContainerResponseContext response) {
        return response.hasEntity() && response.getMediaType() != null && PROBLEM.isCompatible(response.getMediaType());
    }

    /** {@code text/html} by name: a wildcard is what curl, fetch() and a test send, and they get the JSON. */
    private static boolean asksForHtml(ContainerRequestContext request) {
        return request.getAcceptableMediaTypes().stream()
            .anyMatch(type -> type.getType().equals("text") && type.getSubtype().equals("html"));
    }

    private static byte[] resource(String name) {
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(name)) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
