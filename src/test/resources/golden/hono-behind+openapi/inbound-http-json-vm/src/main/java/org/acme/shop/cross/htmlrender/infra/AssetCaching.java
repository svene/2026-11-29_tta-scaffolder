package org.acme.shop.cross.htmlrender.infra;

import io.vertx.ext.web.Router;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Singleton;

/**
 * Lets the browser keep the assets, {@code /assets/<version>/...}, for a year: a new version is a new URL. Your own files
 * under {@code META-INF/resources} have a URL that stays, so they keep Quarkus's default
 * ({@code quarkus.http.static-resources.max-age}, a day).
 * <p>
 * Only an answer that has the file: a cached 404 would outlive its cause. Not {@code /assets/dev/}, a version without a
 * hash, whose content changes under the same URL. Quarkus serves the file itself.
 */
@Singleton
public class AssetCaching {

    private static final String VERSIONED = "/assets/(?!dev/).+";
    private static final String ONE_YEAR = "public, immutable, max-age=31536000";

    void register(@Observes Router router) {
        router.routeWithRegex(VERSIONED).handler(ctx -> {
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
