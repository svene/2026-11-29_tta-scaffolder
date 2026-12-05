package org.acme.shop.feature.reservation;

/** Planted violation: an inbound-module class reaching an outbound port (not a bean, so CDI stays satisfied). */
public class ReservationShortcut {
    public String load(ReservationStoreSPI store) {
        return store.load();
    }
}
