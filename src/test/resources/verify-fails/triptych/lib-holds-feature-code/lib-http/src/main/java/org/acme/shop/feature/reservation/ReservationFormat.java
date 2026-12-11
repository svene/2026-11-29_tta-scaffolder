package org.acme.shop.feature.reservation;

/** Planted violation: feature code in a Library module, which holds only cross code. */
public class ReservationFormat {
    public String format(String name) {
        return name.strip();
    }
}
