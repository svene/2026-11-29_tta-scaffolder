package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the TableOrders route: {@code {"route":"TableOrders","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record TableOrdersEnvelope(String route, TableOrdersVM vm) {

	public TableOrdersEnvelope(TableOrdersVM vm) {
		this("TableOrders", vm);
	}
}
