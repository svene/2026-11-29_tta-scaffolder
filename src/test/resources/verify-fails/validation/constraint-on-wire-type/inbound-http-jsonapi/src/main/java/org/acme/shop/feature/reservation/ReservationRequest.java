package org.acme.shop.feature.reservation;

import jakarta.validation.constraints.NotBlank;

/** Planted: a Wire type with its own copy of the domain value's constraints. */
public record ReservationRequest(@NotBlank String name, String persons) {
}
