package org.acme.shop.feature.order;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the KitchenOrders route: {@code {"route":"KitchenOrders","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record KitchenOrdersEnvelope(String route, KitchenOrdersVM vm) implements UiEnvelope {

	public KitchenOrdersEnvelope(KitchenOrdersVM vm) {
		this("KitchenOrders", vm);
	}

	@Override
	public Html render() {
		return KitchenOrders.render(vm);
	}
}
