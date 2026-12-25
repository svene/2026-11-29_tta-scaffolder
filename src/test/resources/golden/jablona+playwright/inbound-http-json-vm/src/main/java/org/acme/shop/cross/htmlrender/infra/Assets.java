package org.acme.shop.cross.htmlrender.infra;

import io.vertx.ext.web.Router;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Singleton;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The assets of the pages: htmx, Bulma and the project's own scripts, plain files under
 * {@code src/main/resources/META-INF/resources/assets/}, which Quarkus serves as they are. No build step.
 * <p>
 * A page links each with a hash of its content, {@code /assets/js/error-rules.js?v=<hash>}, so the browser may keep it for
 * a year: a changed file is a new URL. Any other URL of an asset, without a hash or with that of another version (which
 * a second instance asks for during a deployment), is checked again at each use. Your own files outside
 * {@code assets/} keep Quarkus's default ({@code quarkus.http.static-resources.max-age}, a day).
 */
@Singleton
class Assets {

    private static final String PATH = "/assets/";
    private static final String ONE_YEAR = "public, immutable, max-age=31536000";

    /** By URL path. Read once: a change restarts the application in dev mode, and needs a new build otherwise. */
    private final Map<String, String> hashes = new ConcurrentHashMap<>();

    /** The URL of a file in {@code assets/}, {@code js/error-rules.js} say; fails if there is none. */
    String url(String file) {
        String hash = hash(PATH + file);
        if (hash == null) throw new IllegalArgumentException("no asset " + file + " in META-INF/resources" + PATH);
        return PATH + file + "?v=" + hash;
    }

    /** Only an answer that has the file gets the header: a cached 404 would outlive its cause. */
    void register(@Observes Router router) {
        router.route(PATH + "*").handler(ctx -> {
            ctx.addHeadersEndHandler(sent -> {
                int status = ctx.response().getStatusCode();
                if (status != 200 && status != 206 && status != 304) return;
                String version = ctx.request().getParam("v");
                boolean current = version != null && version.equals(hash(ctx.normalizedPath()));
                ctx.response().putHeader("Cache-Control", current ? ONE_YEAR : "no-cache");
            });
            ctx.next();
        });
    }

    /** Null if there is no such file. */
    private String hash(String path) {
        return hashes.computeIfAbsent(path, p -> {
            try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream("META-INF/resources" + p)) {
                if (in == null) return null;
                byte[] digest = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                return HexFormat.of().formatHex(digest, 0, 5);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
