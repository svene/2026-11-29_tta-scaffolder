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
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Dev only: the open page reloads by itself after a change to a template, a message, the browser bundle
 * ({@code npm run dev} in ui-browser) or a Java class.
 * <p>
 * Quarkus dev mode looks for changes only when a request comes in, at most every 2 s. So while a page is open, this sends
 * the application a request twice a second. When Quarkus then restarts, it closes the push channel of every page; the
 * page opens it again and hears {@code DevReload} with the build id, the time of this start. A page that sees a
 * different id than before reloads (hx-ui-events).
 * <p>
 * Without an open page nothing is sent, and a change waits for the next request as in any Quarkus project.
 */
@IfBuildProfile("dev")
@ApplicationScoped
public class QuarkusDevReload {

    private static final long POLL_MS = 500;
    private static final String PATH = "/dev-reload";

    @ConfigProperty(name = "quarkus.http.port", defaultValue = "8080")
    int port;

    @Inject
    UiEventsSSE uiEventsSSE;

    @Inject
    Vertx vertx;

    private final String id = String.valueOf(System.currentTimeMillis());
    private volatile boolean waiting;
    private HttpClient http;
    private long timer;

    /** Answers nothing: Quarkus has looked for changes before the request gets here. */
    void answer(@Observes Router router) {
        router.get(PATH).handler(ctx -> ctx.response().setStatusCode(204).end());
    }

    void start(@Observes StartupEvent event) {
        http = vertx.createHttpClient();
        timer = vertx.setPeriodic(POLL_MS, t -> request());
    }

    /** Dev mode keeps Vert.x across its restarts, and with it a timer that nobody cancels. */
    @PreDestroy
    void stop() {
        vertx.cancelTimer(timer);
        if (http != null) http.close();
    }

    /** One at a time: the request that finds a change is answered after the restart. */
    private void request() {
        if (waiting || !uiEventsSSE.hasOpenPages()) return;
        waiting = true;
        http.request(new RequestOptions().setMethod(HttpMethod.GET).setHost("localhost").setPort(port).setURI(PATH))
            .compose(HttpClientRequest::send)
            .compose(HttpClientResponse::body)
            .onComplete(answer -> waiting = false);
    }

    /** A page just opened the channel: it learns the build id it is on. */
    void onChannelOpened(@Observes UiChannelOpened event) {
        uiEventsSSE.broadcast(UiEventName.DevReload.name(), id);
    }
}
