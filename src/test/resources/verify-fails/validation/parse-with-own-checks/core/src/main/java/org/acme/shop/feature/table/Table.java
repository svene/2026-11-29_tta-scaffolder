package org.acme.shop.feature.table;

import java.util.List;

/** Planted: parse() checks by hand instead of through ConstructorValidation. */
public record Table(int seats) implements ParsedTable {

    public static ParsedTable parse(int seats) {
        return seats > 0 ? new Table(seats) : new ParsedTable.Invalid(List.of("seats must be positive"));
    }
}
