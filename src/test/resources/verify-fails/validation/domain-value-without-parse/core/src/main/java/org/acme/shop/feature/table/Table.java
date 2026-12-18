package org.acme.shop.feature.table;

import io.github.svene.tta.validation.DomainValue;
import jakarta.validation.constraints.Positive;

/** Planted: a domain value whose ParsedTable the processor generates, but which offers no parse(). */
@DomainValue
public record Table(@Positive int seats) implements ParsedTable {

    public Table { TableConstraints.requireValid(seats); }
}
