package org.acme.shop.cross.htmlrender.infra;

import io.vertx.ext.web.Router;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Singleton;

/**
 * Lets the browser keep the bundle for good. Its name holds a hash of its content ({@code hx-hono-<hash>.js}, see
 * {@code bundle.mjs}), so a changed bundle has another URL, which the shell names ({@link Shell#CACHE_CONTROL}).
 * <p>
 * Only an answer that has the file: a cached 404 would outlive its cause. Quarkus serves the file itself.
 */
@Singleton
public class BundleCaching {

    private static final String HASHED = "/js/hono/hx-hono-[A-Z0-9]+\\.js(\\.map)?";
    private static final String ONE_YEAR = "public, immutable, max-age=31536000";

    void register(@Observes Router router) {
        router.routeWithRegex(HASHED).handler(ctx -> {
            ctx.addHeadersEndHandler(sent -> {
                int status = ctx.response().getStatusCode();
                if (status == 200 || status == 206 || status == 304) {
                    ctx.response().putHeader("Cache-Control", ONE_YEAR);
                }
            });
            ctx.next();
        });
    }
}
