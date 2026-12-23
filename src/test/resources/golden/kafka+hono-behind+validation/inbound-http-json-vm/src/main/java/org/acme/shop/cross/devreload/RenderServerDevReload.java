package org.acme.shop.cross.devreload;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.UiChannelOpened;
import org.acme.shop.cross.htmlrender.infra.UiEventsSSE;
import io.quarkus.arc.profile.IfBuildProfile;
import io.quarkus.runtime.StartupEvent;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpClientRequest;
import io.vertx.core.http.HttpClientResponse;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.RequestOptions;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.handler.FileSystemAccess;
import io.vertx.ext.web.handler.StaticHandler;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.nio.file.Path;

/**
 * Dev only: polls the build id on the {@code /health} of the Render server ({@code npm run dev} in ui-hono) and pushes the
 * UI event {@code DevReload} over {@code /ui-events} when it changes, and to every page that opens the channel. The id is
 * the time of the Render server's start or of its last rebuild of the browser bundle; a page that sees a different id
 * than before reloads (hx-ui-events). While the Render server restarts, it does not answer, and the id stays.
 * <p>
 * It also serves the assets that {@code npm run dev} writes, straight from the disk: as a resource directory of
 * app-server, dev mode would serve its copy of them, which is up to 2 s behind, and a page that reloads at once would
 * get the old bundle.
 * <p>
 * Java changes need no help: Quarkus dev mode restarts on the next request.
 */
@IfBuildProfile("dev")
@ApplicationScoped
public class RenderServerDevReload {

    private static final long POLL_MS = 500;

    @ConfigProperty(name = "render-server.url", defaultValue = "http://127.0.0.1:3000")
    String url;

    /** Relative to the dev-mode working directory, which is app-server. */
    @ConfigProperty(name = "dev-reload.assets", defaultValue = "../ui-hono/dist/dev/assets")
    String assets;

    @Inject
    UiEventsSSE uiEventsSSE;

    @Inject
    Vertx vertx;

    private volatile String id;
    private HttpClient http;
    private long timer;

    /** The URL stays the same while the bundle changes, so the browser must ask each time. */
    void serveAssets(@Observes Router router) {
        StaticHandler files = StaticHandler.create(FileSystemAccess.ROOT, Path.of(assets).toAbsolutePath().normalize().toString())
            .setCachingEnabled(false);
        router.get("/assets/dev/*").handler(ctx -> {
            ctx.response().putHeader("Cache-Control", "no-cache");
            files.handle(ctx);
        });
    }

    void start(@Observes StartupEvent event) {
        http = vertx.createHttpClient();
        timer = vertx.setPeriodic(POLL_MS, t -> poll());
    }

    /** Dev mode keeps Vert.x across its restarts, and with it a timer that nobody cancels. */
    @PreDestroy
    void stop() {
        vertx.cancelTimer(timer);
        if (http != null) http.close();
    }

    private void poll() {
        http.request(new RequestOptions().setMethod(HttpMethod.GET).setAbsoluteURI(url + "/health").setTimeout(POLL_MS))
            .compose(HttpClientRequest::send)
            .compose(HttpClientResponse::body)
            .map(body -> body.toJsonObject().getString("devId"))
            .onSuccess(current -> {
                if (current == null || current.equals(id)) return;
                id = current;
                broadcast();
            });
    }

    /** A page just opened the channel: it learns the build id it is on. */
    void onChannelOpened(@Observes UiChannelOpened event) {
        if (id != null) broadcast();
    }

    private void broadcast() {
        uiEventsSSE.broadcast(UiEventName.DevReload.name(), id);
    }
}
