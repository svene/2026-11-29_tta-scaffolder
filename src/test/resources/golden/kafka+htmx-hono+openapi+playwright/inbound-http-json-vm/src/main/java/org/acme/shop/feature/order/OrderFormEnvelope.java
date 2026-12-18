package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the OrderForm route: {@code {"route":"OrderForm","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record OrderFormEnvelope(String route, OrderFormVM vm) {

	public OrderFormEnvelope(OrderFormVM vm) {
		this("OrderForm", vm);
	}
}
