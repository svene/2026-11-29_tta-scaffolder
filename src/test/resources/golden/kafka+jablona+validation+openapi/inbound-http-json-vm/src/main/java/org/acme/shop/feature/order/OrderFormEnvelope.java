package org.acme.shop.feature.order;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the OrderForm route: {@code {"route":"OrderForm","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record OrderFormEnvelope(String route, OrderFormVM vm) implements UiEnvelope {

	public OrderFormEnvelope(OrderFormVM vm) {
		this("OrderForm", vm);
	}

	@Override
	public Html render() {
		return OrderForm.render(vm);
	}
}
