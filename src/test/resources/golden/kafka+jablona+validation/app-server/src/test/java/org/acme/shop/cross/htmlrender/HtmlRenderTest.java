package org.acme.shop.cross.htmlrender;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.specification.RequestSpecification;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import org.acme.shop.cross.htmlrender.infra.UiPageResponse;
import org.acme.shop.cross.htmlrender.infra.UiResponse;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;

/**
 * What Quarkus makes of a request for HTML: document or fragment, in which language, and what the User gets when a
 * Receiver or a template fails. Without {@code text/html} the same URLs answer JSON: the other tests of this module.
 */
@QuarkusTest
class HtmlRenderTest {

	private static final String BROWSER = "text/html,application/xhtml+xml,*/*;q=0.8";
	private static final String PROBLEM = "application/problem+json";

	static class Failing {
		/** Stands for a Receiver that throws: runs after the match, so the mappers and the response filter see the same. */
		@ServerRequestFilter
		public void receiver(ContainerRequestContext request) {
			if ("receiver".equals(request.getHeaderString("X-Fail"))) throw new IllegalStateException("secret");
		}

		/** Stands for a template that throws: it gets a view model of null. Runs before the filter that renders. */
		@ServerResponseFilter(priority = 6000)
		public void template(ContainerRequestContext request, ContainerResponseContext response) {
			if (!"template".equals(request.getHeaderString("X-Fail"))) return;
			UiResponse part = response.getEntity() instanceof UiPageResponse page ? page.parts().getFirst() : (UiResponse) response.getEntity();
			UiResponse broken = new UiResponse(part.route(), null);
			response.setEntity(response.getEntity() instanceof UiPageResponse page ? new UiPageResponse(page.page(), List.of(broken)) : broken);
		}
	}

	private static RequestSpecification pageLoad() {
		return given().accept(BROWSER);
	}

	private static RequestSpecification htmx() {
		return given().accept("text/html").header("HX-Request", "true");
	}

	private static RequestSpecification invalidForm() {
		return htmx().contentType("application/x-www-form-urlencoded").formParam("name", "").formParam("persons", "x");
	}

	@Test
	void withoutTextHtml_aPageUrlIsJson() {
		given().when().get("/tables").then().statusCode(200).contentType("application/json")
			.body("page", is("Tables")).body("parts[0].route", is("TablesPage"));
	}

	@Test
	void aPageLoad_getsTheWholeDocument_andNoSharedCacheKeepsIt() {
		pageLoad().when().get("/tables").then().statusCode(200).contentType("text/html")
			.header("Cache-Control", "private")
			.header("Vary", allOf(containsString("Accept"), containsString("Cookie"), containsString("Accept-Language"),
				containsString("HX-Request"), containsString("HX-Request-Type")))
			.body(startsWith("<!doctype html>")).body(containsString("<html lang=\"en\">"))
			.body(containsString("<title>Tables - shop</title>"))
			.body(containsString("<a class=\"navbar-item\" href=\"/kitchen\">Kitchen</a>"))
			.body(containsString("<li id=\"tables-row-1\">Table 1 (2 seats)"));
	}

	@Test
	void anHtmxRequest_getsAFragment_unlessItReplacesTheWholeBody() {
		htmx().when().get("/tables").then().statusCode(200).body(startsWith("<title>Tables - shop</title>")).body(not(containsString("<html")));
		htmx().header("HX-Request-Type", "full").when().get("/tables").then().statusCode(200).body(startsWith("<!doctype html>"));
	}

	@Test
	void aComponent_isRenderedToo() {
		htmx().when().get("/uiroute/OrderForm?id=1").then().statusCode(200).contentType("text/html")
			.body(not(containsString("<title>")))
			.body(containsString("hx-get=\"/uiroute/OrderForm?id=1\"")).body(containsString("hx-post=\"/tables/1/orders\""));
	}

	@Test
	void theOrderLists_alsoRefetchOnceTheKitchenHasAnOrder() {
		for (String url : List.of("/uiroute/KitchenOrders", "/uiroute/TableOrderList?id=1")) {
			htmx().when().get(url).then().statusCode(200).body(containsString("OrderPlaced from:body, OrderReceived from:body, "));
		}
	}

	@Test
	void theLanguage_isTheCookies_elseTheBrowsers_elseEnglish() {
		pageLoad().header("Accept-Language", "fr, en;q=0.5, de-CH;q=0.8").when().get("/tables")
			.then().body(containsString("<html lang=\"de\">")).body(containsString("<title>Tische - shop</title>"))
			.body(containsString("<option value=\"de\" selected>Deutsch</option>"));
		pageLoad().header("Accept-Language", "de").cookie("lang", "en").when().get("/tables").then().body(containsString("<html lang=\"en\">"));
		pageLoad().header("Accept-Language", "de").cookie("lang", "fr").when().get("/tables").then().body(containsString("<html lang=\"de\">"));
	}

	@Test
	void aFormsFields_carryTheValidationMessages_translated() {
		htmx().cookie("lang", "de").when().get("/uiroute/ReservationForm").then()
			.body(containsString("name=\"name\" required=\"\" data-validity-value-missing=\"darf nicht leer sein\">"));
	}

	@Test
	void theRoot_redirectsToTheDefaultPage() {
		pageLoad().redirects().follow(false).when().get("/")
			.then().statusCode(302).header("Location", endsWith("/restaurant"));
	}

	@Test
	void theInternalPathOfThePages_isNotFound() {
		given().when().get("/uipage/Tables").then().statusCode(404);
	}

	@Test
	void theAssetsOfThePage_areServedForGood() throws IOException {
		Path assets = Path.of("target/classes/META-INF/resources/assets");
		try (Stream<Path> files = Files.walk(assets)) {
			assertThat(files.filter(file -> file.endsWith("js/front.js"))).as("the browser bundle ui-browser built, in " + assets).hasSize(1);
		}
		String page = pageLoad().when().get("/tables").asString();
		List<String> urls = Pattern.compile("(?:src|href)=\"(/assets/[^\"]+)\"").matcher(page).results().map(match -> match.group(1)).toList();
		assertThat(urls).hasSize(4);
		for (String url : urls) {
			given().when().get(url).then().statusCode(200).header("Cache-Control", allOf(containsString("max-age=31536000"), containsString("immutable")));
		}
	}

	@Test
	void aFailingReceiverOrTemplate_onAPageLoad_isTheErrorPage() {
		for (String failing : List.of("receiver", "template")) {
			for (String path : List.of("/tables", "/uiroute/TablesPage")) {
				pageLoad().header("X-Fail", failing).when().get(path)
					.then().statusCode(500).contentType("text/html").body(containsString("cannot be shown right now"));
			}
		}
	}

	@Test
	void aFailingReceiverOrTemplate_forHtmx_isProblemDetails() {
		for (String failing : List.of("receiver", "template")) {
			htmx().header("X-Fail", failing).when().get("/tables")
				.then().statusCode(500).contentType(PROBLEM).body("status", is(500)).body("text", nullValue());
		}
	}

	@Test
	void a404_onAPageLoad_isTheOtherErrorPage() {
		pageLoad().when().get("/uiroute/OrderForm?id=999")
			.then().statusCode(404).contentType("text/html")
			.body(containsString("does not exist")).body(containsString("href=\"/\""));
	}

	@Test
	void problemDetails_getTheirTexts_forHtmxOnly() {
		invalidForm().header("Accept-Language", "de").when().post("/reservations")
			.then().statusCode(400).contentType(PROBLEM)
			.body("errors[0].detail", is("must not be blank")).body("errors[0].text", is("darf nicht leer sein"))
			.body("errors[1].text", is("muss eine Zahl sein")); // the project's own, from de.json
		htmx().header("Accept-Language", "de").when().post("/tables/5/leave")
			.then().statusCode(409).contentType(PROBLEM).body("text", is("Tisch 5 ist nicht besetzt."));
		invalidForm().header("HX-Request", "false").when().post("/reservations")
			.then().statusCode(400).contentType(PROBLEM).body("status", is(400)).body("errors[0].text", nullValue());
	}
}
