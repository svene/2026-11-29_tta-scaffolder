package org.acme.shop.feature.reservation;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the PendingBookings route: {@code {"route":"PendingBookings","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record PendingBookingsEnvelope(String route, PendingBookingsVM vm) implements UiEnvelope {

	public PendingBookingsEnvelope(PendingBookingsVM vm) {
		this("PendingBookings", vm);
	}

	@Override
	public Html render() {
		return PendingBookings.render(vm);
	}
}
