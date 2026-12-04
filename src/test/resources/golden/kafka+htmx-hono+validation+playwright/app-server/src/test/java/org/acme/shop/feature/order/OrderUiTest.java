package org.acme.shop.feature.order;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

/**
 * The {route, vm} envelopes of the htmx order slice. A submitted order reaches the OrderList only after its round trip
 * through Kafka, so that test waits for it.
 */
@QuarkusTest
class OrderUiTest {

	@Test
	void pageIsAnEnvelope() {
		given().accept(ContentType.JSON)
			.when().get("/uiroute/OrderPage")
			.then().statusCode(200)
			.body("route", equalTo("OrderPage"))
			.body("vm.form.item", equalTo(""))
			.body("vm.form.quantity", equalTo(""));
	}

	@Test
	void invalidInputIs400WithTheFormEnvelope() {
		given().contentType(ContentType.URLENC).formParam("item", " ").formParam("quantity", "x")
			.when().post("/orders")
			.then().statusCode(400)
			.body("route", equalTo("OrderForm"))
			.body("vm.quantity", equalTo("x"))
			.body("vm.errors.item", equalTo("must not be blank"))
			.body("vm.errors.quantity", equalTo("must be a number"));
	}

	@Test
	void submittingIs204WithTheEventAndTheOrderComesBackFromKafka() {
		given().contentType(ContentType.URLENC).formParam("item", "ui-soup").formParam("quantity", "2")
			.when().post("/orders")
			.then().statusCode(204)
			.header("HX-Trigger", "OrderSubmitted");
		await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
			given().when().get("/uiroute/OrderList")
				.then().statusCode(200)
				.body("vm.items.item", hasItem("ui-soup"))
				.body("vm.items.quantity", hasItem(2)));
	}
}
