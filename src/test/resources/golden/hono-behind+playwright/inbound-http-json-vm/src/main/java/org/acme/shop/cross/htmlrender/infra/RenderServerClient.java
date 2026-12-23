package org.acme.shop.cross.htmlrender.infra;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.runtime.annotations.RegisterForReflection;
import io.smallrye.mutiny.Uni;
import io.vertx.core.Vertx;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpClientOptions;
import io.vertx.core.http.HttpClientRequest;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.RequestOptions;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Calls the Render server (ui-hono). Never blocks: the answer arrives on an event loop. No retry, no circuit breaker. Of
 * the User's request it sends on only what decides the language, the {@code lang} cookie and Accept-Language: the Render
 * server gets no credentials.
 * <p>
 * {@code @ApplicationScoped}, not {@code @Singleton}: Quarkus creates {@link HtmlRenderFilter} during static
 * initialisation, when there is no Vertx yet; the client proxy puts this bean off to the first call.
 */
@ApplicationScoped
public class RenderServerClient {

    /** What decides the User's language; either may be null. */
    @RegisterForReflection
    record Language(String cookie, String accepted) {
    }

    /** The Envelope as the Receiver answered it: a page's ({@code page}, {@code parts}) or a component's ({@code route}, {@code vm}). */
    @RegisterForReflection
    record RenderRequest(boolean fragment, Object envelope) {
    }

    /** Not reachable, or no complete answer in time. */
    static final class Unavailable extends RuntimeException {
        Unavailable(Throwable cause) {
            super(cause.toString(), cause);
        }
    }

    /** It answered, but not with a 200: a template failed. */
    static final class RenderFailed extends RuntimeException {
        RenderFailed(int status) {
            super("Render server answered " + status);
        }
    }

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final String url;
    private final Duration timeout;
    private final Duration problemTextTimeout;

    @Inject
    RenderServerClient(Vertx vertx, ObjectMapper mapper,
                       @ConfigProperty(name = "render-server.url", defaultValue = "http://127.0.0.1:3000") String url,
                       @ConfigProperty(name = "render-server.timeout", defaultValue = "2s") Duration timeout,
                       @ConfigProperty(name = "render-server.problem-text-timeout", defaultValue = "500ms") Duration problemTextTimeout) {
        // Vert.x's default pool has 5 connections: a sixth concurrent render would wait for one of them.
        this.http = vertx.createHttpClient(new HttpClientOptions().setMaxPoolSize(50));
        this.mapper = mapper;
        this.url = url;
        this.timeout = timeout;
        this.problemTextTimeout = problemTextTimeout;
    }

    @PreDestroy
    void close() {
        http.close();
    }

    Uni<byte[]> html(RenderRequest request, Language language) {
        return post("/render", request, language, timeout);
    }

    Uni<byte[]> problemText(Object problem, Language language) {
        return post("/problem-text", problem, language, problemTextTimeout);
    }

    private Uni<byte[]> post(String path, Object body, Language language, Duration timeout) {
        byte[] json;
        try {
            json = mapper.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            return Uni.createFrom().failure(e);
        }
        RequestOptions options = new RequestOptions().setAbsoluteURI(url + path).setMethod(HttpMethod.POST)
            .setTimeout(timeout.toMillis())
            .putHeader("Content-Type", "application/json");
        if (language.cookie() != null) options.putHeader("Cookie", "lang=" + language.cookie());
        if (language.accepted() != null) options.putHeader("Accept-Language", language.accepted());
        AtomicReference<HttpClientRequest> sent = new AtomicReference<>();
        return Uni.createFrom().<byte[]>emitter(emitter -> http.request(options)
                // Reading the body is part of this callback, on the event loop. As a further compose of the calling thread
                // it could come after the answer, whose body would then be gone: a 200 without a body.
                .compose(request -> {
                    sent.set(request);
                    return request.send(Buffer.buffer(json)).compose(response -> response.body().map(answer -> {
                        if (response.statusCode() != 200) throw new RenderFailed(response.statusCode());
                        return answer.getBytes();
                    }));
                })
                .onSuccess(emitter::complete)
                .onFailure(emitter::fail))
            // The timeout below cancels. An answer that stops half way would otherwise keep its connection for good.
            .onCancellation().invoke(() -> {
                if (sent.get() != null) sent.get().reset();
            })
            // The whole exchange, the wait for a pooled connection and the body included.
            .ifNoItem().after(timeout).fail()
            .onFailure(e -> !(e instanceof RenderFailed)).transform(Unavailable::new);
    }
}
