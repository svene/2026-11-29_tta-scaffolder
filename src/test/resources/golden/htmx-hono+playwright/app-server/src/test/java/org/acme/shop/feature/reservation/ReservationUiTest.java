package org.acme.shop.feature.reservation;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

/** The {route, vm} envelopes of the htmx reservation slice: what the Hono templates in the browser receive. */
@QuarkusTest
class ReservationUiTest {

	@Test
	void pageIsAnEnvelope() {
		given().accept(ContentType.JSON)
			.when().get("/uiroute/ReservationPage")
			.then().statusCode(200)
			.body("route", equalTo("ReservationPage"))
			.body("vm.form.name", equalTo(""))
			.body("vm.form.persons", equalTo(""));
	}

	@Test
	void unknownRouteIs404() {
		given().when().get("/uiroute/NoSuchRoute").then().statusCode(404);
	}

	@Test
	void invalidInputIs400WithTheFormEnvelope() {
		given().contentType(ContentType.URLENC).formParam("name", " ").formParam("persons", "x")
			.when().post("/reservations")
			.then().statusCode(400)
			.body("route", equalTo("ReservationForm"))
			.body("vm.persons", equalTo("x"))
			.body("vm.errors.name", equalTo("must not be blank"))
			.body("vm.errors.persons", equalTo("must be a number"));
	}

	@Test
	void acceptingIs204WithTheEvent() {
		given().contentType(ContentType.URLENC).formParam("name", "Ada").formParam("persons", "3")
			.when().post("/reservations")
			.then().statusCode(204)
			.header("HX-Trigger", "ReservationAccepted");
		given().when().get("/uiroute/ReservationList")
			.then().statusCode(200)
			.body("vm.items.name", hasItem("Ada"))
			.body("vm.items.persons", hasItem(3));
	}
}
