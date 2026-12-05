package org.acme.shop.feature.reservation;

/** An outbound port, so the planted inbound class has something to bypass the Handler with. */
public interface ReservationStoreSPI {
    String load();
}
