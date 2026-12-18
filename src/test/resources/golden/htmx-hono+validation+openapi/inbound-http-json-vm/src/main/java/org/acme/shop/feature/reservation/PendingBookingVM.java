package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

import java.time.Duration;
import java.time.Instant;

/**
 * View model of the PendingBooking route: one request and its {@code state}, {@code waiting}, {@code confirmed} or
 * {@code declined}. While waiting the row re-fetches itself; once decided it stops: a confirmed request re-fetches the
 * occupied tables, a declined one shows why. {@code text} is what the row shows.
 */
@RegisterForReflection
public record PendingBookingVM(long id, String state, String text) {

	public static PendingBookingVM of(Booking booking, Instant now) {
		return switch (booking.status()) {
			case PENDING -> new PendingBookingVM(booking.id(), "waiting", "Waiting: "
				+ BookingTexts.guests(booking.name(), booking.persons()) + ", waiting "
				+ Duration.between(booking.requestedAt(), now).toSeconds() + " s");
			case CONFIRMED, ENDED -> new PendingBookingVM(booking.id(), "confirmed",
				BookingTexts.guests(booking.name(), booking.persons()) + ": table " + booking.table());
			case DECLINED -> new PendingBookingVM(booking.id(), "declined", "No table free for " + booking.persons());
		};
	}
}
