package org.acme.shop.feature.reservation;

/** Planted: builds the domain value from untrusted input without parse(). */
class ReservationShortcut {

    static Reservation fromRequest(String name, int persons) {
        return new Reservation(name, persons);
    }
}
