package org.acme.shop.cross.htmlrender.app;

import org.acme.shop.cross.htmlrender.infra.UiRoute;
import org.acme.shop.cross.htmlrender.infra.UiRouteCatalog;
import org.acme.shop.cross.htmlrender.infra.UiRouteReceiver;
import org.acme.shop.cross.htmlrender.infra.UiRouteSource;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * Every component route, i.e. every {@code /uiroute/{name}} the browser can fetch and every template the route tables of
 * the feature slices ({@code *-routes.ts}) map.
 * <p>
 * The source of truth for both sides: typescript-generator turns it into the {@code UiRouteName} union, and
 * routes.ts, which joins them, declares {@code satisfies Record<UiRouteName, RouteDefinition>}, so a missing or
 * misspelled template breaks {@code tsc --noEmit}; {@link UiRouteReceiver} fails the boot when a value has no
 * {@link UiRouteSource}.
 */
public enum UiRouteName implements UiRoute {
    RestaurantPage,
    ReservationForm,
    PendingBookings,
    PendingBooking,
    OccupiedTables,
    TablesPage,
    TableOrders,
    OrderForm,
    TableOrderList,
    KitchenPage,
    KitchenOrders,
    ;

    /** Hands every value to the infra side ({@link UiRouteReceiver}), which cannot name this enum. */
    @Singleton
    static class Catalog implements UiRouteCatalog {

        @Override
        public List<UiRouteName> all() {
            return List.of(values());
        }
    }
}
