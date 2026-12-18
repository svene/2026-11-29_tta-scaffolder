package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * One occupied table: its number, the id of the booking that sits there, and what the row shows, "Table 3 (4 seats):
 * Miller, 3 persons".
 */
@RegisterForReflection
public record OccupiedTableVM(int number, long booking, String text) {
}
