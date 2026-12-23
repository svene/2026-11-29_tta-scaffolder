package org.acme.shop.cross.htmlrender.infra;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.UriInfo;

/**
 * Answers every Page URL with its page envelope. The Page URLs are data (the Page table), JAX-RS paths are annotations:
 * {@link HtmlRenderFilter} forwards a GET of a Page URL here, and answers a request for this internal path itself with a
 * 404, so it cannot be used to get around an access rule on the Page URL.
 */
@RunOnVirtualThread
@Path(UiPageReceiver.PATH)
public class UiPageReceiver {

    static final String PATH = "/uipage/";

    @Inject
    UiPageCatalog pages;

    @Inject
    UiRouteReceiver routes;

    @GET
    @Path("{name}")
    @Produces(MediaType.APPLICATION_JSON)
    public UiPageResponse page(@PathParam("name") String name, @Context UriInfo uriInfo) {
        UiPageDefinition page = pages.all().stream().filter(p -> p.name().equals(name)).findFirst()
            .orElseThrow(NotFoundException::new);
        return new UiPageResponse(page.name(), page.routes().stream()
            .map(route -> routes.respond(route.route().name(), query(uriInfo.getQueryParameters(), route.query())))
            .toList());
    }

    /** The request's query; the Page table's own query wins. */
    static MultivaluedMap<String, String> query(MultivaluedMap<String, String> request, String fixed) {
        MultivaluedMap<String, String> query = new MultivaluedHashMap<>(request);
        if (fixed != null) {
            for (String pair : fixed.split("&")) {
                int eq = pair.indexOf('=');
                query.putSingle(eq < 0 ? pair : pair.substring(0, eq), eq < 0 ? "" : pair.substring(eq + 1));
            }
        }
        return query;
    }
}
