package org.acme.shop.feature.reservation;

/** An outbound port, so the planted Library module class has something to use. */
public interface ReservationStoreSPI {
    String load();
}
