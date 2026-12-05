package org.acme.shop.feature.table;

import jakarta.validation.constraints.Positive;

import static org.acme.shop.cross.validation.ConstructorValidation.declaredConstructor;
import static org.acme.shop.cross.validation.ConstructorValidation.validateParameters;

/** Planted: a domain value that implements ParsedTable but offers no parse(). */
public record Table(@Positive int seats) implements ParsedTable {

    public Table {
        if (!validateParameters(declaredConstructor(Table.class, int.class), seats).isEmpty()) {
            throw new IllegalArgumentException("seats must be positive");
        }
    }
}
