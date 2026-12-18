package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/** One request in the reservation history: when it came, and what became of it. */
@RegisterForReflection
public record BookingRowVM(String time, String text) {

	static BookingRowVM of(Booking booking) {
		String guests = BookingTexts.guests(booking.name(), booking.persons());
		String text = switch (booking.status()) {
			case PENDING -> guests + ": waiting";
			case CONFIRMED -> guests + ": table " + booking.table() + " since " + BookingTexts.time(booking.decidedAt());
			case DECLINED -> guests + ": declined at " + BookingTexts.time(booking.decidedAt()) + ", no table free";
			case ENDED -> guests + ": table " + booking.table() + ", " + BookingTexts.time(booking.decidedAt())
				+ " to " + BookingTexts.time(booking.endedAt());
		};
		return new BookingRowVM(BookingTexts.time(booking.requestedAt()), text);
	}
}
