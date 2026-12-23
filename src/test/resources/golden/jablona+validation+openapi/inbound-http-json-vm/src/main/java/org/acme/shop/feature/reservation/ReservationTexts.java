package org.acme.shop.feature.reservation;

import org.acme.shop.cross.htmlrender.generated.Msg;

/** The sentences that several templates share or that depend on a status: one Message code each. */
final class ReservationTexts {

	private ReservationTexts() {
	}

	/** "Smith, 1 person", "Smith, 2 persons". */
	static String guests(String name, int persons) {
		return Msg.reservationTableGuests(Msg.name(name), Msg.persons(persons));
	}

	/** "Table 3 (4 seats): Miller, 3 persons". */
	static String occupied(OccupiedTableVM table) {
		return Msg.reservationTableOccupied(Msg.guests(guests(table.name(), table.persons())), Msg.number(table.number()), Msg.seats(table.seats()));
	}

	/** The same, or "Table 1 (2 seats): free" without a name. */
	static String table(TableRowVM table) {
		return table.name() == null
			? Msg.reservationTableFree(Msg.number(table.number()), Msg.seats(table.seats()))
			: Msg.reservationTableOccupied(Msg.guests(guests(table.name(), table.persons())), Msg.number(table.number()), Msg.seats(table.seats()));
	}

	/** What became of a request. The status says which of the nullable fields are there (see BookingRowVM). */
	static String history(BookingRowVM row) {
		String guests = guests(row.name(), row.persons());
		return switch (row.status()) {
			case "pending" -> Msg.reservationHistoryPending(Msg.guests(guests));
			case "confirmed" -> Msg.reservationHistoryConfirmed(Msg.guests(guests), Msg.since(row.decidedAt()), Msg.table(row.table()));
			case "declined" -> Msg.reservationHistoryDeclined(Msg.at(row.decidedAt()), Msg.guests(guests));
			default -> Msg.reservationHistoryEnded(Msg.from(row.decidedAt()), Msg.guests(guests), Msg.table(row.table()), Msg.to(row.endedAt()));
		};
	}
}
