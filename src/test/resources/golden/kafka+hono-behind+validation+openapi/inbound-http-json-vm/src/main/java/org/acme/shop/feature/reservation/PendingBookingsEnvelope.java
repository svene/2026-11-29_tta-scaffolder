package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the PendingBookings route: {@code {"route":"PendingBookings","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record PendingBookingsEnvelope(String route, PendingBookingsVM vm) {

	public PendingBookingsEnvelope(PendingBookingsVM vm) {
		this("PendingBookings", vm);
	}
}
