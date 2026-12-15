package org.acme.shop.feature.reservation;

/** One occupied table: its number and what the row shows, "Table 3 (4 seats): Miller, 3 persons". */
public record OccupiedTableVM(int number, String label) {
}
