package org.acme.shop.feature.reservation;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/** A field the spec does not document. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookingJson(long id, String name, int persons, String status, Integer table,
                          String requestedAt, String decidedAt, String endedAt, String ticket) {

    static BookingJson of(Booking booking) {
        return new BookingJson(booking.id(), booking.name(), booking.persons(), booking.status().name(), booking.table(),
            text(booking.requestedAt()), text(booking.decidedAt()), text(booking.endedAt()), "T-1");
    }

    private static String text(Instant instant) {
        return instant == null ? null : instant.toString();
    }
}
