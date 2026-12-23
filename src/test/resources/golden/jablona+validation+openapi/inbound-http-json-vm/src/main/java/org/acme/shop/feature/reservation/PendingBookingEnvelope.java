package org.acme.shop.feature.reservation;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the PendingBooking route: {@code {"route":"PendingBooking","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record PendingBookingEnvelope(String route, PendingBookingVM vm) implements UiEnvelope {

	public PendingBookingEnvelope(PendingBookingVM vm) {
		this("PendingBooking", vm);
	}

	@Override
	public Html render() {
		return PendingBooking.render(vm);
	}
}
