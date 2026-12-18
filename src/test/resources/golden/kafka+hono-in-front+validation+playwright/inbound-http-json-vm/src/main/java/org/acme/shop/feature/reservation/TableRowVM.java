package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/** One table: its number and what the row shows, "Table 1 (2 seats): free" or who sits there. */
@RegisterForReflection
public record TableRowVM(int number, String text) {
}
