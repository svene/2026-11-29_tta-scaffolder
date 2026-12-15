package org.acme.shop.cross.htmlrender;

import org.acme.shop.cross.htmlrender.infra.UiEventsSSE;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The push channel {@code GET /ui-events}: it answers {@code text/event-stream}, a UI event reaches an open stream as a
 * named message with its id in the data (never in the SSE {@code id:} field), and a comment line, the heartbeat, goes
 * to every open stream ({@code %test.ui-events.heartbeat=1s}).
 */
@QuarkusTest
class UiEventsSSETest {

	@TestHTTPResource("/ui-events")
	URI channel;

	@Inject
	UiEventsSSE uiEvents;

	@Test
	void streams_ui_events_with_the_id_in_the_data_and_a_heartbeat() throws Exception {
		HttpRequest request = HttpRequest.newBuilder(channel).header("Accept", "text/event-stream").build();
		HttpResponse<Stream<String>> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofLines());
		// The lines of messages, without the blank separators; the heartbeat comments (":") are only counted, since one
		// can arrive between any two messages.
		BlockingQueue<String> lines = new LinkedBlockingQueue<>();
		AtomicInteger heartbeats = new AtomicInteger();
		Thread reader = Thread.startVirtualThread(() -> response.body().forEach(line -> {
			if (line.equals(":")) {
				heartbeats.incrementAndGet();
			} else if (!line.isEmpty()) {
				lines.add(line);
			}
		}));
		try {
			assertThat(response.statusCode()).isEqualTo(200);
			assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(type -> assertThat(type).startsWith("text/event-stream"));
			assertThat(next(lines)).as("the stream is open").isEqualTo(": open");

			uiEvents.broadcast("OrderPlaced", "4711");
			assertThat(next(lines)).isEqualTo("event: OrderPlaced");
			assertThat(next(lines)).as("the id is in the data").isEqualTo("data: {\"id\":\"4711\"}");

			uiEvents.broadcast("GuestsLeft");
			assertThat(next(lines)).isEqualTo("event: GuestsLeft");
			assertThat(next(lines)).as("without an id").isEqualTo("data: {}");

			await().atMost(10, TimeUnit.SECONDS).untilAtomic(heartbeats, org.hamcrest.Matchers.greaterThanOrEqualTo(1));
			assertThat(lines).as("no SSE id: field, which would stick to every later message").noneMatch(line -> line.startsWith("id:"));
		} finally {
			response.body().close();
			reader.interrupt();
		}
	}

	private static String next(BlockingQueue<String> lines) throws InterruptedException {
		String line = lines.poll(10, TimeUnit.SECONDS);
		assertThat(line).as("a line of the stream within 10 s").isNotNull();
		return line;
	}
}
