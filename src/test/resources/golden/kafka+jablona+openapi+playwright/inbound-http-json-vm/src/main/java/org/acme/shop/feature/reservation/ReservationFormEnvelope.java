package org.acme.shop.feature.reservation;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the ReservationForm route: {@code {"route":"ReservationForm","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record ReservationFormEnvelope(String route, ReservationFormVM vm) implements UiEnvelope {

	public ReservationFormEnvelope(ReservationFormVM vm) {
		this("ReservationForm", vm);
	}

	@Override
	public Html render() {
		return ReservationForm.render(vm);
	}
}
