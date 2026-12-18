package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the KitchenOrders route: {@code {"route":"KitchenOrders","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record KitchenOrdersEnvelope(String route, KitchenOrdersVM vm) {

	public KitchenOrdersEnvelope(KitchenOrdersVM vm) {
		this("KitchenOrders", vm);
	}
}
