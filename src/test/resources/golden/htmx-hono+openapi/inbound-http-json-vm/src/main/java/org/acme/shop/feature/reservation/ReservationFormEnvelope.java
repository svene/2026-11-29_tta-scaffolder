package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the ReservationForm route: {@code {"route":"ReservationForm","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record ReservationFormEnvelope(String route, ReservationFormVM vm) {

	public ReservationFormEnvelope(ReservationFormVM vm) {
		this("ReservationForm", vm);
	}
}
