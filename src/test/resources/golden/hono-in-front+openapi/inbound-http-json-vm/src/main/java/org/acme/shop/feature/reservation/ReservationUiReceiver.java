package org.acme.shop.feature.reservation;

import org.acme.shop.cross.table.TableHandler;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;

import java.time.Instant;

/**
 * The reservation slice's Component routes: each answers its route's Envelope, the view model its template renders.
 * Read only. PendingBooking names its request with the query parameter {@code id}; an unknown id is a 404. Paths,
 * verbs, parameters and media types come from ReservationUiContract, generated from inbound-http-json-vm.yaml.
 */
@RunOnVirtualThread
public class ReservationUiReceiver implements ReservationUiContract {

	@Inject
	ReservationHandler reservationHandler;

	@Inject
	TableHandler tableHandler;

	@Override
	public Response restaurantPage() {
		return Response.ok(new RestaurantPageEnvelope(restaurant())).build();
	}

	@Override
	public Response reservationForm() {
		return Response.ok(new ReservationFormEnvelope(ReservationFormVM.EMPTY)).build();
	}

	@Override
	public Response pendingBookings() {
		return Response.ok(new PendingBookingsEnvelope(pending())).build();
	}

	@Override
	public Response pendingBooking(Integer id) {
		if (id == null) {
			throw new NotFoundException("No such booking");
		}
		return Response.ok(new PendingBookingEnvelope(pending(id))).build();
	}

	@Override
	public Response occupiedTables() {
		return Response.ok(new OccupiedTablesEnvelope(occupied())).build();
	}

	@Override
	public Response tablesPage() {
		return Response.ok(new TablesPageEnvelope(tables())).build();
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
