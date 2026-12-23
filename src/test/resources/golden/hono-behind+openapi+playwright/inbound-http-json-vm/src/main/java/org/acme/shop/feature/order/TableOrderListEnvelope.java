package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the TableOrderList route: {@code {"route":"TableOrderList","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record TableOrderListEnvelope(String route, TableOrderListVM vm) {

	public TableOrderListEnvelope(TableOrderListVM vm) {
		this("TableOrderList", vm);
	}
}
