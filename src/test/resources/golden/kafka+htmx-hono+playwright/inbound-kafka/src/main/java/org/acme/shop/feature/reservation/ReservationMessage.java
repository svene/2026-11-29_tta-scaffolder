package org.acme.shop.feature.reservation;

/** The wire shape of a message on topic "reservation". */
public record ReservationMessage(String name, int persons) {
}
