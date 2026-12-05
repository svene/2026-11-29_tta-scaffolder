package org.acme.shop.feature.table;

import jakarta.validation.ConstraintViolation;

import java.util.Set;

public sealed interface ParsedTable permits Table, ParsedTable.Invalid {

    record Invalid(Set<ConstraintViolation<Table>> violations) implements ParsedTable {
    }
}
