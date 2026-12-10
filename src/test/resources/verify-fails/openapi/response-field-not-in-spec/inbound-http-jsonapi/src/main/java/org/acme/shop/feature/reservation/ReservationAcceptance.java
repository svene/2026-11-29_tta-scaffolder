package org.acme.shop.feature.reservation;

/** A field the spec does not document. */
public record ReservationAcceptance(String message, String ticket) {

    public ReservationAcceptance(String message) {
        this(message, "T-1");
    }
}
