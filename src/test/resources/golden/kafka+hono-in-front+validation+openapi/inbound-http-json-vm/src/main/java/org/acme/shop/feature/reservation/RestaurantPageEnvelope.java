package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the RestaurantPage route: {@code {"route":"RestaurantPage","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record RestaurantPageEnvelope(String route, RestaurantPageVM vm) {

	public RestaurantPageEnvelope(RestaurantPageVM vm) {
		this("RestaurantPage", vm);
	}
}
