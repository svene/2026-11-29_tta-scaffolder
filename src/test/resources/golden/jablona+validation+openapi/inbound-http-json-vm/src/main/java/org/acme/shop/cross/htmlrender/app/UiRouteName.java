package org.acme.shop.cross.htmlrender.app;

/**
 * Every Component route, as Java constants for the templates, which take the URL from here,
 * {@code UiRouteName.KitchenOrders.url()}. The spec (inbound-http-json-vm.yaml) is the source of truth, its
 * {@code /uiroute/{name}} paths; {@code UiRouteNameTest} compares them with these constants. In {@code cross}, unlike
 * the Contracts: a template may load a component of another feature, whose Contract it must not name.
 */
public enum UiRouteName {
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

    /** The URL of the component without parameters. A non-default {@code quarkus.http.root-path} means changing it here. */
    public String url() {
        return "/uiroute/" + name();
    }

    /** The URL of the component for one entity. */
    public String url(long id) {
        return url() + "?id=" + id;
    }
}
