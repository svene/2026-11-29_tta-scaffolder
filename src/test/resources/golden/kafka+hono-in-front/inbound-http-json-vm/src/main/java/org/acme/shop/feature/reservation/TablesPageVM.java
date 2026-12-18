package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.table.TableState;

import java.util.List;

/** View model of the TablesPage route: every table with who sits there, and every request, oldest first. */
@RegisterForReflection
public record TablesPageVM(List<TableRowVM> tables, List<BookingRowVM> history) {

	static TablesPageVM of(List<TableState> tables, List<Booking> bookings) {
		return new TablesPageVM(
			tables.stream().map(state -> new TableRowVM(state.table().number(), BookingTexts.table(state))).toList(),
			bookings.stream().map(BookingRowVM::of).toList());
	}
}
