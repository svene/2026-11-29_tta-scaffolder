package org.acme.shop.feature.reservation;

import org.acme.shop.cross.table.TableState;

import java.util.List;

/** View model of the OccupiedTables route: every table somebody sits at, by number. */
public record OccupiedTablesVM(List<OccupiedTableVM> items) {

	static OccupiedTablesVM of(List<TableState> tables) {
		return new OccupiedTablesVM(tables.stream()
			.filter(TableState::occupied)
			.map(state -> new OccupiedTableVM(state.table().number(), BookingTexts.table(state)))
			.toList());
	}
}
