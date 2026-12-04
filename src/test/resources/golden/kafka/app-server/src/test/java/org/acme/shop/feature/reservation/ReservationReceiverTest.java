package org.acme.shop.feature.reservation;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;

/** Drives the reservation slice end to end: HTTP -> ReservationReceiver (inbound-http-jsonapi) -> ReservationHandler (core). */
@QuarkusTest
class ReservationReceiverTest {

    @Inject
    ReservationHandler reservationHandler;

    @Test
    void accepts_validInput() {
        given().contentType("application/json").body("{\"name\": \"accepted-guest\", \"persons\": 3}")
            .when().post("/api/reservations")
            .then().statusCode(201).body("message", is("accepted-guest: 3 persons"));
        assertThat(reservationHandler.accepted()).contains(new Reservation("accepted-guest", 3));
    }

    @Test
    void accepts_personsAsText() {
        given().contentType("application/json").body("{\"name\": \"text-guest\", \"persons\": \"4\"}")
            .when().post("/api/reservations")
            .then().statusCode(201);
    }

    @Test
    void rejects_everyViolation_withFieldAndMessage() {
        given().contentType("application/json").body("{\"name\": \" \", \"persons\": \"abc\"}")
            .when().post("/api/reservations")
            .then().statusCode(400)
            .body("field", contains("name", "persons"))
            .body("message", contains("must not be blank", "must be a number"));
    }

    @Test
    void rejects_personsNotPositive() {
        given().contentType("application/json").body("{\"name\": \"guest\", \"persons\": 0}")
            .when().post("/api/reservations")
            .then().statusCode(400)
            .body("field", contains("persons"))
            .body("message", contains("must be greater than 0"));
    }

    @Test
    void rejects_nonNumericPersons() {
        given().contentType("application/json").body("{\"name\": \"rejected-guest\", \"persons\": \"abc\"}")
            .when().post("/api/reservations")
            .then().statusCode(400)
            .body("field", contains("persons"))
            .body("message", contains("must be a number"));
        assertThat(reservationHandler.accepted()).extracting(Reservation::name).doesNotContain("rejected-guest");
    }

    @Test
    void rejects_missingFields() {
        given().contentType("application/json").body("{}")
            .when().post("/api/reservations")
            .then().statusCode(400)
            .body("field", contains("name", "persons"));
    }
}
