package org.acme.shop.feature.order;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the TableOrders route: {@code {"route":"TableOrders","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record TableOrdersEnvelope(String route, TableOrdersVM vm) implements UiEnvelope {

	public TableOrdersEnvelope(TableOrdersVM vm) {
		this("TableOrders", vm);
	}

	@Override
	public Html render() {
		return TableOrders.render(vm);
	}
}
