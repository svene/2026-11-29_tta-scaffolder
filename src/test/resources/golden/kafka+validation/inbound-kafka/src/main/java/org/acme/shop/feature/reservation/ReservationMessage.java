package org.acme.shop.feature.reservation;

/**
 * The wire shape of a message on topic "reservation". Everything is text, so a non-number persons reaches
 * {@link Reservation#parse(String, String)} and is reported as a violation instead of failing deserialization.
 */
public record ReservationMessage(String name, String persons) {
}
