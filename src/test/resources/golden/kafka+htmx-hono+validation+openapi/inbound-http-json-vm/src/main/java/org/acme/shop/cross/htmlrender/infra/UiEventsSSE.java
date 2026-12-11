package org.acme.shop.cross.htmlrender.infra;

import io.quarkus.vertx.web.Route;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The server-sent-event stream {@code /js/ui-events.js} listens on, for events that do not come back with a response
 * the browser is waiting for (e.g. a Kafka message that arrived). {@link #broadcast} sends an event name to every open
 * page, which fires it on {@code document.body}: components re-fetch on it like on an {@code HX-Trigger} event
 * ({@code hx-trigger="X from:body"}). Takes the name as a String, since infra cannot name the app's UiEventName.
 */
@ApplicationScoped
public class UiEventsSSE {

	private final Set<HttpServerResponse> clients = ConcurrentHashMap.newKeySet();

	@Route(path = "/ui-events", methods = Route.HttpMethod.GET)
	void stream(RoutingContext ctx) {
		HttpServerResponse response = ctx.response();
		response.putHeader("Content-Type", "text/event-stream");
		response.putHeader("Cache-Control", "no-cache");
		response.setChunked(true);
		clients.add(response);
		response.closeHandler(v -> clients.remove(response));
		response.write("event: connected\ndata: ok\n\n");
	}

	/** Sends the event to every open page, as an unnamed SSE message whose data is the event name. */
	public void broadcast(String eventName) {
		clients.forEach(response -> {
			try {
				response.write("data: " + eventName + "\n\n");
			} catch (RuntimeException e) {
				clients.remove(response);
			}
		});
	}
}
