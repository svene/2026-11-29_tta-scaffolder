package org.acme.shop.cross.htmlrender;

import org.acme.shop.cross.contract.InvalidInput;
import io.quarkus.test.common.TestResourceScope;
import io.quarkus.test.common.WithTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import jakarta.ws.rs.container.ContainerRequestContext;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;

/**
 * What Quarkus makes of a request for HTML: which one goes to the Render server and with what, and what the User gets
 * when a Receiver or the Render server fails. A stub ({@link RenderServerStub}) stands for the Render server; ui-hono's
 * own tests cover the HTML.
 * <p>
 * {@code @InvalidInput}: the spec describes the JSON the Receivers answer, not what becomes of it here.
 */
@QuarkusTest
@InvalidInput
@WithTestResource(value = RenderServerStub.class, scope = TestResourceScope.GLOBAL)
class HtmlRenderTest {

	private static final String BROWSER = "text/html,application/xhtml+xml,*/*;q=0.8";
	private static final String PROBLEM = "application/problem+json";

	/** Stands for a Receiver that throws: runs after the match, so the mappers and the response filter see the same. */
	static class Failing {
		@ServerRequestFilter
		public void fail(ContainerRequestContext request) {
			if (request.getHeaderString("X-Fail") != null) throw new IllegalStateException("secret");
		}
	}

	private static RequestSpecification pageLoad(String renderServer) {
		return given().accept(BROWSER).cookie("lang", renderServer);
	}

	private static RequestSpecification htmx(String renderServer) {
		return given().accept("text/html").header("HX-Request", "true").cookie("lang", renderServer);
	}

	private static RequestSpecification invalidForm(String renderServer) {
		return htmx(renderServer).accept("text/html, application/problem+json")
			.contentType("application/x-www-form-urlencoded").formParam("name", "").formParam("persons", "0");
	}

	@Test
	void withoutTextHtml_aPageUrlIsJson() {
		given().when().get("/tables").then().statusCode(200).contentType("application/json")
			.body("page", is("Tables")).body("parts[0].route", is("TablesPage"));
	}

	@Test
	void aPageLoad_getsTheWholeDocument_andNoSharedCacheKeepsIt() {
		pageLoad(RenderServerStub.ECHO).when().get("/tables").then().statusCode(200).contentType("text/html")
			.header("Cache-Control", "private")
			.header("Vary", allOf(containsString("Accept"), containsString("Cookie"), containsString("Accept-Language"),
				containsString("HX-Request"), containsString("HX-Request-Type")))
			.body(startsWith("/render\n")).body(containsString("\"fragment\":false")).body(containsString("\"page\":\"Tables\""));
	}

	@Test
	void anHtmxRequest_getsAFragment_unlessItReplacesTheWholeBody() {
		htmx(RenderServerStub.ECHO).when().get("/tables").then().statusCode(200).body(containsString("\"fragment\":true"));
		htmx(RenderServerStub.ECHO).header("HX-Request-Type", "full").when().get("/tables")
			.then().statusCode(200).body(containsString("\"fragment\":false"));
	}

	@Test
	void aComponent_isRenderedToo() {
		htmx(RenderServerStub.ECHO).when().get("/uiroute/TablesPage").then().statusCode(200).contentType("text/html")
			.body(containsString("\"route\":\"TablesPage\""));
	}

	/**
	 * A race: RenderServerClient must be ready to read the answer's body before the answer comes, or the body is lost and
	 * the User gets an empty 200. Requests that come in bursts, as a page's do, showed it on a machine with few cores.
	 */
	@Test
	void requestsInBursts_neverGetAnEmptyAnswer() throws InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + RestAssured.port + "/uiroute/TablesPage"))
			.header("Accept", "text/html").header("HX-Request", "true").header("Cookie", "lang=" + RenderServerStub.ECHO).build();
		int empty = 0;
		try (HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
			for (int burst = 0; burst < 500; burst++) {
				List<CompletableFuture<HttpResponse<String>>> answers = Stream.generate(() ->
					http.sendAsync(request, HttpResponse.BodyHandlers.ofString())).limit(3).toList();
				for (CompletableFuture<HttpResponse<String>> answer : answers) {
					assertThat(answer.join().statusCode()).isEqualTo(200);
					if (answer.join().body().isEmpty()) empty++;
				}
				Thread.sleep(3);
			}
		}
		assertThat(empty).as("empty answers of 1500").isZero();
	}

	@Test
	void theRenderServer_getsTheLanguageAndNoCredentials() {
		pageLoad(RenderServerStub.ECHO).cookie("session", "secret").header("Authorization", "Bearer secret")
			.header("Accept-Language", "de").when().get("/tables")
			.then().statusCode(200).body(containsString("accept-language=de")).body(containsString("cookie=lang=echo"))
			.body(not(containsString("secret")));
	}

	@Test
	void theRoot_redirectsToTheDefaultPage() {
		pageLoad(RenderServerStub.ECHO).redirects().follow(false).when().get("/")
			.then().statusCode(302).header("Location", endsWith("/restaurant"));
	}

	@Test
	void theAssets_areServedForGood() throws IOException {
		Path assets = Path.of("target/classes/META-INF/resources/assets");
		List<Path> bundles;
		try (Stream<Path> files = Files.walk(assets)) {
			bundles = files.filter(file -> file.endsWith("js/front.js")).toList();
		}
		assertThat(bundles).as("the browser bundle ui-hono built, in " + assets).isNotEmpty();
		given().when().get("/assets/" + assets.relativize(bundles.getFirst()).toString().replace('\\', '/'))
			.then().statusCode(200).header("Cache-Control", allOf(containsString("max-age=31536000"), containsString("immutable")));
	}

	@Test
	void aFailingReceiver_onAPageLoad_isTheErrorPage() {
		for (String path : List.of("/tables", "/uiroute/TablesPage")) {
			pageLoad(RenderServerStub.ECHO).header("X-Fail", "1").when().get(path)
				.then().statusCode(500).contentType("text/html").body(containsString("cannot be shown right now"));
		}
	}

	@Test
	void aFailingReceiver_forHtmx_isProblemDetails() {
		htmx("").header("X-Fail", "1").when().get("/tables")
			.then().statusCode(500).contentType(PROBLEM).body("status", is(500));
	}

	@Test
	void a404_onAPageLoad_isTheOtherErrorPage() {
		pageLoad(RenderServerStub.ECHO).when().get("/uiroute/OrderForm?id=999")
			.then().statusCode(404).contentType("text/html")
			.body(containsString("does not exist")).body(containsString("href=\"/\""));
	}

	@Test
	void problemDetails_getTheirTexts_forHtmxOnly() {
		// noFilters: the stub's echo is no problem details, which the Contract test would refuse
		invalidForm(RenderServerStub.ECHO).noFilters().when().post("/reservations")
			.then().statusCode(400).contentType(PROBLEM).body(startsWith("/problem-text\n"));
		invalidForm(RenderServerStub.ECHO).header("HX-Request", "false").when().post("/reservations")
			.then().statusCode(400).contentType(PROBLEM).body("status", is(400));
	}

	@Test
	void noRenderServer_isA503_andTheRestGoesOn() {
		pageLoad("").when().get("/tables")
			.then().statusCode(503).contentType("text/html").body(containsString("try again in a moment"));
		htmx("").when().get("/tables").then().statusCode(503).contentType(PROBLEM).body("status", is(503));
		theOriginalProblem(invalidForm("").when().post("/reservations").then());
		given().when().get("/tables").then().statusCode(200).body("page", is("Tables"));
	}

	@Test
	void aHangingRenderServer_isA503AfterTheTimeout_andAFormWaitsLess() {
		pageLoad(RenderServerStub.HANG).when().get("/tables")
			.then().statusCode(503).contentType("text/html").time(greaterThanOrEqualTo(2500L));
		theOriginalProblem(invalidForm(RenderServerStub.HANG).when().post("/reservations").then().time(lessThan(2500L)));
	}

	@Test
	void anAnswerThatBreaksOff_isA503_andNothingOfItIsSent() {
		pageLoad(RenderServerStub.HALF).when().get("/tables")
			.then().statusCode(503).contentType("text/html").body(not(containsString("half")));
		theOriginalProblem(invalidForm(RenderServerStub.HALF).when().post("/reservations").then());
	}

	@Test
	void aTemplateThatFails_isA500() {
		pageLoad(RenderServerStub.FAIL).when().get("/tables")
			.then().statusCode(500).contentType("text/html").body(containsString("cannot be shown right now"));
		htmx(RenderServerStub.FAIL).when().get("/tables").then().statusCode(500).contentType(PROBLEM).body("status", is(500));
		theOriginalProblem(invalidForm(RenderServerStub.FAIL).when().post("/reservations").then());
	}

	/** Without the Render server's texts the form shows the English {@code detail}. */
	private static void theOriginalProblem(ValidatableResponse response) {
		response.statusCode(400).contentType(PROBLEM).body("status", equalTo(400))
			.body("errors[0]", hasKey("detail")).body("errors[0]", not(hasKey("text")));
	}
}
