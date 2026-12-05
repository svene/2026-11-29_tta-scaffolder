package org.acme.shop.feature.table;

import java.util.List;

public sealed interface ParsedTable permits Table, ParsedTable.Invalid {

    record Invalid(List<String> problems) implements ParsedTable {
    }
}
