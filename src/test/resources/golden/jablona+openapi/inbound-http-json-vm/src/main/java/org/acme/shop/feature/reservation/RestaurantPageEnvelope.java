package org.acme.shop.feature.reservation;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the RestaurantPage route: {@code {"route":"RestaurantPage","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record RestaurantPageEnvelope(String route, RestaurantPageVM vm) implements UiEnvelope {

	public RestaurantPageEnvelope(RestaurantPageVM vm) {
		this("RestaurantPage", vm);
	}

	@Override
	public Html render() {
		return RestaurantPage.render(vm);
	}
}
