package org.acme.shop.feature.example;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

/** The {route, vm} envelopes of the htmx example: what the Hono templates in the browser receive. */
@QuarkusTest
class ExampleUiTest {

	@Test
	void pageIsAnEnvelope() {
		given().accept(ContentType.JSON)
			.when().get("/uiroute/ExamplePage")
			.then().statusCode(200)
			.body("route", equalTo("ExamplePage"))
			.body("vm.form.name", equalTo(""))
			.body("vm.form.count", equalTo(""));
	}

	@Test
	void unknownRouteIs404() {
		given().when().get("/uiroute/NoSuchRoute").then().statusCode(404);
	}

	@Test
	void invalidInputIs400WithTheFormEnvelope() {
		given().contentType(ContentType.URLENC).formParam("name", " ").formParam("count", "x")
			.when().post("/example")
			.then().statusCode(400)
			.body("route", equalTo("ExampleForm"))
			.body("vm.count", equalTo("x"))
			.body("vm.errors.name", equalTo("must not be blank"))
			.body("vm.errors.count", equalTo("must be a number"));
	}

	@Test
	void acceptingIs204WithTheEvent() {
		given().contentType(ContentType.URLENC).formParam("name", "Ada").formParam("count", "3")
			.when().post("/example")
			.then().statusCode(204)
			.header("HX-Trigger", "ExampleAccepted");
		given().when().get("/uiroute/ExampleList")
			.then().statusCode(200)
			.body("vm.items.name", hasItem("Ada"))
			.body("vm.items.count", hasItem(3));
	}
}
