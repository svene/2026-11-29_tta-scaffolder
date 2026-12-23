package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;

import java.util.List;

/**
 * The page envelope of the Kitchen page: {@code {"page":"Kitchen","parts":[{"route":"KitchenPage","vm":{…}}]}}. The
 * parts are the Envelopes of its Component routes, in order; the spec has a schema for each position, Java has no type
 * for that, so the constructor takes them typed.
 */
@RegisterForReflection
public record KitchenUiPage(String page, List<Object> parts) {

	public KitchenUiPage(KitchenPageEnvelope kitchenPage) {
		this("Kitchen", List.of(kitchenPage));
	}
}
