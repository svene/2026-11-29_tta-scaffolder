package org.acme.shop.feature.reservation;

/**
 * View model of the RestaurantPage route: the reservation form, the requests still waiting for a decision, and the
 * occupied tables.
 */
public record RestaurantPageVM(ReservationFormVM form, PendingBookingsVM pending, OccupiedTablesVM occupied) {
}
