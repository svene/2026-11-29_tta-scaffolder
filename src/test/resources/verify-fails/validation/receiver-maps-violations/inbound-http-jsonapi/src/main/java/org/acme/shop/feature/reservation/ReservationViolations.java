package org.acme.shop.feature.reservation;

import jakarta.validation.ConstraintViolation;

import java.util.List;
import java.util.Set;

/** Planted: maps violations itself instead of through FieldViolation.of. */
final class ReservationViolations {

    private ReservationViolations() {
    }

    static List<String> messages(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream().map(ConstraintViolation::getMessage).toList();
    }
}
