package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the PendingBooking route: {@code {"route":"PendingBooking","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record PendingBookingEnvelope(String route, PendingBookingVM vm) {

	public PendingBookingEnvelope(PendingBookingVM vm) {
		this("PendingBooking", vm);
	}
}
