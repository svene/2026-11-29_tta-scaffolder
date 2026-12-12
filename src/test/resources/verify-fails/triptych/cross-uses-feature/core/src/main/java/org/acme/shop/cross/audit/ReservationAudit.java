package org.acme.shop.cross.audit;

import org.acme.shop.feature.reservation.Reservation;

/** Planted violation: a cross slice using a feature slice. */
public final class ReservationAudit {
    private ReservationAudit() {
    }

    public static String describe(Reservation reservation) {
        return reservation.name() + " for " + reservation.persons();
    }
}
