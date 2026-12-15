package org.acme.shop.feature.reservation;

import org.acme.shop.cross.table.Table;
import org.acme.shop.cross.table.TableState;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** The texts the reservation views show for guests, tables and times, in one place. */
final class BookingTexts {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

	private BookingTexts() {
	}

	/** "1 person", "3 persons". */
	static String persons(int persons) {
		return persons == 1 ? "1 person" : persons + " persons";
	}

	/** "Smith, 2 persons". */
	static String guests(String name, int persons) {
		return name + ", " + persons(persons);
	}

	/** "Table 3 (4 seats): Miller, 3 persons", or "Table 1 (2 seats): free". */
	static String table(TableState state) {
		return table(state.table()) + (state.occupied() ? guests(state.guest(), state.persons()) : "free");
	}

	/** "Table 3 (4 seats): Miller, 3 persons". */
	static String table(Table table, Booking booking) {
		return table(table) + guests(booking.name(), booking.persons());
	}

	private static String table(Table table) {
		return "Table " + table.number() + " (" + table.seats() + " seats): ";
	}

	/** The time of day, "19:04:12". */
	static String time(Instant instant) {
		return TIME.format(instant);
	}
}
