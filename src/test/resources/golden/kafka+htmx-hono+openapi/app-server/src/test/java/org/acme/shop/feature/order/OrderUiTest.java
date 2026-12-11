package org.acme.shop.feature.order;

import org.acme.shop.cross.contract.InvalidInput;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.jboss.logmanager.ExtLogRecord;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

/**
 * The order slice as the htmx UI sees it: the {route, vm} envelopes the Hono templates in the browser receive, the
 * Field constraints of the OrderForm, and the answers of OrderActionReceiver: 204 plus an event, or problem details
 * of type invalid-input that the form-problems extension shows on the fields. A submitted order reaches
 * the OrderList only after its round trip through Kafka, so that test waits for it.
 */
@QuarkusTest
class OrderUiTest {

	private static final String INVALID_INPUT = "https://example.org/problems/invalid-input";

	@Test
	void pageIsAnEnvelope() {
		given().accept(ContentType.JSON)
			.when().get("/uiroute/OrderPage")
			.then().statusCode(200)
			.body("route", equalTo("OrderPage"))
			.body("vm.form.constraints.item", equalTo(Map.of("required", "")));
	}

	@Test
	void formRouteAnswersTheFieldConstraints() {
		given().accept(ContentType.JSON)
			.when().get("/uiroute/OrderForm")
			.then().statusCode(200)
			.body("route", equalTo("OrderForm"))
			.body("vm.constraints.item", equalTo(Map.of("required", "")))
			.body("vm.constraints.quantity", equalTo(Map.of("type", "number", "inputmode", "numeric", "step", "1", "min", "1")));
	}

	@Test
	@InvalidInput
	void invalidInputIs400ProblemDetailsWithAPointerAndDetailPerField() {
		given().contentType(ContentType.URLENC).formParam("item", " ").formParam("quantity", "x")
			.when().post("/orders")
			.then().statusCode(400)
			.contentType("application/problem+json")
			.body("type", equalTo(INVALID_INPUT))
			.body("status", equalTo(400))
			.body("errors.pointer", contains("#/item", "#/quantity"))
			.body("errors.detail", contains("must not be blank", "must be a number"));
	}

	@Test
	@InvalidInput
	void aNonNumericQuantityIsReported() {
		assertOnlyViolation("soup", "x", "quantity", "must be a number");
	}

	@Test
	@InvalidInput
	void aBlankItemIsReported() {
		assertOnlyViolation("   ", "2", "item", "must not be blank");
	}

	@Test
	@InvalidInput
	void aQuantityBelowTheLimitIsReported() {
		assertOnlyViolation("soup", "0", "quantity", "must be greater than 0");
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

	@Test
	@InvalidInput
	void theReceiptIsLoggedWithTheRawInputAlsoWhenInvalid() {
		List<String> messages = new CopyOnWriteArrayList<>();
		Handler handler = new Handler() {
			@Override
			public void publish(LogRecord record) {
				messages.add(record instanceof ExtLogRecord ext ? ext.getFormattedMessage() : record.getMessage());
			}

			@Override
			public void flush() {}

			@Override
			public void close() {}
		};
		Logger logger = Logger.getLogger(OrderActionReceiver.class.getName());
		logger.addHandler(handler);
		try {
			given().contentType(ContentType.URLENC).formParam("item", "raw-soup").formParam("quantity", " x ")
				.when().post("/orders")
				.then().statusCode(400);
		} finally {
			logger.removeHandler(handler);
		}
		assertThat(messages).contains("ORDER_FORM_RECEIVED item=raw-soup quantity= x ");
		assertThat(messages).anyMatch(message -> message.startsWith("ORDER_FORM_INVALID "));
	}

	private static void assertOnlyViolation(String item, String quantity, String field, String detail) {
		given().contentType(ContentType.URLENC).formParam("item", item).formParam("quantity", quantity)
			.when().post("/orders")
			.then().statusCode(400)
			.contentType("application/problem+json")
			.body("type", equalTo(INVALID_INPUT))
			.body("errors.pointer", contains("#/" + field))
			.body("errors.detail", contains(detail));
	}
}
