package org.acme.shop.cross.problem;

import org.acme.shop.feature.reservation.ReservationStoreSPI;

/** Planted violation: a Library module class using an outbound port (not a bean, so CDI stays satisfied). */
public class ProblemStoreLookup {
    public String load(ReservationStoreSPI store) {
        return store.load();
    }
}
