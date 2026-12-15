package org.acme.shop.feature.reservation;

/** One table: its number and what the row shows, "Table 1 (2 seats): free" or who sits there. */
public record TableRowVM(int number, String text) {
}
