package org.acme.shop.cross.table;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;

/**
 * Inbound adapter of the tables: answers which table is free and who sits at the others, from {@link TableHandler}.
 * In cross, like the tables themselves: the reservation and order slices change them, and both may read them.
 * The path, verb and media type come from {@link TableContract}, generated from the spec.
 */
@RunOnVirtualThread
public class TableReceiver implements TableContract {

    @Inject
    TableHandler tableHandler;

    @Override
    public Response tables() {
        return Response.ok(tableHandler.tables().stream().map(TableJson::of).toList()).build();
    }
}
