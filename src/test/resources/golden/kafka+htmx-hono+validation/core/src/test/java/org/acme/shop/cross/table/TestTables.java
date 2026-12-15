package org.acme.shop.cross.table;

import jakarta.enterprise.event.Event;
import jakarta.enterprise.event.NotificationOptions;
import jakarta.enterprise.util.TypeLiteral;

import java.lang.annotation.Annotation;
import java.util.List;
import java.util.concurrent.CompletionStage;

/** {@link TableHandler}s for unit tests of the slices that use it, without the CDI container. */
public final class TestTables {

    private TestTables() {
    }

    /** A TableHandler whose {@link TableFreed} events are added to {@code freed} instead of going to observers. */
    public static TableHandler recordingFreed(List<TableFreed> freed) {
        TableHandler tables = new TableHandler();
        tables.tableFreed = new Recording<>(freed);
        return tables;
    }

    /** Collects what is fired; the CDI container would deliver it to observers instead. */
    private record Recording<T>(List<T> fired) implements Event<T> {

        @Override
        public void fire(T event) {
            fired.add(event);
        }

        @Override
        public <U extends T> CompletionStage<U> fireAsync(U event) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <U extends T> CompletionStage<U> fireAsync(U event, NotificationOptions options) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Event<T> select(Annotation... qualifiers) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <U extends T> Event<U> select(Class<U> subtype, Annotation... qualifiers) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <U extends T> Event<U> select(TypeLiteral<U> subtype, Annotation... qualifiers) {
            throw new UnsupportedOperationException();
        }
    }
}
