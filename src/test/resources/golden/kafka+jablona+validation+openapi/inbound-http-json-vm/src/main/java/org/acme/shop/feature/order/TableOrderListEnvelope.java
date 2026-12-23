package org.acme.shop.feature.order;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the TableOrderList route: {@code {"route":"TableOrderList","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record TableOrderListEnvelope(String route, TableOrderListVM vm) implements UiEnvelope {

	public TableOrderListEnvelope(TableOrderListVM vm) {
		this("TableOrderList", vm);
	}

	@Override
	public Html render() {
		return TableOrderList.render(vm);
	}
}
