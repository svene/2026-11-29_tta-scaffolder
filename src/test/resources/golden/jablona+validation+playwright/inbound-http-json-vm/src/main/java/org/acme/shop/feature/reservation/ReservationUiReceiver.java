package org.acme.shop.feature.reservation;

import org.acme.shop.cross.htmlrender.app.UiRouteName;
import org.acme.shop.cross.htmlrender.infra.UiComponent;
import org.acme.shop.cross.htmlrender.infra.UiRouteSource;
import org.acme.shop.cross.table.TableHandler;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;

import java.time.Instant;
import java.util.Map;

/**
 * The reservation slice's component routes: each with its view model and the template that renders it. Read only. PendingBooking
 * names its request with the query parameter {@code id}; an unknown or malformed id is a 404.
 */
@ApplicationScoped
public class ReservationUiReceiver implements UiRouteSource {

	@Inject
	ReservationHandler reservationHandler;

	@Inject
	TableHandler tableHandler;

	@Override
	public Map<UiRouteName, UiComponent<?>> routes() {
		return Map.of(
			UiRouteName.RestaurantPage, new UiComponent<>(_ -> restaurant(), RestaurantPage::render),
			UiRouteName.ReservationForm, new UiComponent<>(_ -> ReservationFormVM.EMPTY, ReservationForm::render),
			UiRouteName.PendingBookings, new UiComponent<>(_ -> pending(), PendingBookings::render),
			UiRouteName.PendingBooking, new UiComponent<>(query -> pending(id(query.getFirst("id"))), PendingBooking::render),
			UiRouteName.OccupiedTables, new UiComponent<>(_ -> occupied(), OccupiedTables::render),
			UiRouteName.TablesPage, new UiComponent<>(_ -> tables(), TablesPage::render));
	}

	/** The query parameter {@code id} as a number; anything else names no request, so it is a 404. */
	private static long id(String id) {
		if (id == null || !id.matches("\\d{1,18}")) {
			throw new NotFoundException("No such booking: " + id);
		}
		return Long.parseLong(id);
	}

	private RestaurantPageVM restaurant() {
		return new RestaurantPageVM(ReservationFormVM.EMPTY, pending(), occupied());
	}

	private PendingBookingsVM pending() {
		return PendingBookingsVM.of(reservationHandler.bookings(), Instant.now());
	}

	private PendingBookingVM pending(long id) {
		return reservationHandler.booking(id)
			.map(booking -> PendingBookingVM.of(booking, Instant.now()))
			.orElseThrow(() -> new NotFoundException("No such booking: " + id));
	}

	private OccupiedTablesVM occupied() {
		return OccupiedTablesVM.of(reservationHandler.bookings(), tableHandler.tables());
	}

	private TablesPageVM tables() {
		return TablesPageVM.of(tableHandler.tables(), reservationHandler.bookings());
	}
}
