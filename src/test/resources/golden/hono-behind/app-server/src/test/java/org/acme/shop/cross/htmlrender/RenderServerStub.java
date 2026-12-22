package org.acme.shop.cross.htmlrender;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;

/**
 * Stands for the Render server in the {@code @QuarkusTest}s, for all of them ({@link HtmlRenderTest} registers it): none
 * needs the real one or meets one that happens to run on port 3000. Without a wish it behaves like no Render server at
 * all, it closes the connection. A test says what it wants in the {@code lang} cookie, which Quarkus sends on.
 */
public class RenderServerStub implements QuarkusTestResourceLifecycleManager {

	/** Answers what it was sent: the path, the headers and the body. */
	static final String ECHO = "echo";
	static final String HANG = "hang";
	/** Starts an answer and breaks off. */
	static final String HALF = "half";
	static final String FAIL = "fail";

	/** Longer than the default, so that a test can tell it from the shorter one for problem texts. */
	static final String TIMEOUT = "3s";

	private HttpServer server;

	@Override
	public Map<String, String> start() {
		try {
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		server.createContext("/", RenderServerStub::answer);
		server.start();
		return Map.of("render-server.url", "http://127.0.0.1:" + server.getAddress().getPort(),
			"render-server.timeout", TIMEOUT);
	}

	@Override
	public void stop() {
		if (server != null) server.stop(0);
	}

	private static void answer(HttpExchange exchange) throws IOException {
		String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		String cookie = exchange.getRequestHeaders().getFirst("Cookie");
		switch (cookie == null ? "" : cookie.replaceFirst("^lang=", "")) {
			case ECHO -> {
				Map<String, String> headers = new TreeMap<>();
				exchange.getRequestHeaders().forEach((name, values) -> headers.put(name.toLowerCase(), String.join(",", values)));
				byte[] echo = (exchange.getRequestURI() + "\n" + headers + "\n" + body).getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, echo.length);
				exchange.getResponseBody().write(echo);
				exchange.close();
			}
			case HANG -> { } // never answered; stop() closes the connection
			case HALF -> {
				exchange.sendResponseHeaders(200, 1000);
				exchange.getResponseBody().write("<p>half".getBytes(StandardCharsets.UTF_8));
				exchange.getResponseBody().flush();
				exchange.close();
			}
			case FAIL -> {
				exchange.sendResponseHeaders(500, -1);
				exchange.close();
			}
			default -> exchange.close();
		}
	}
}
