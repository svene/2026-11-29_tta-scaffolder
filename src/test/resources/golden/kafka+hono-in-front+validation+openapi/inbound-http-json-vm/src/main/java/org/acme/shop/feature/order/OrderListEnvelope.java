package org.acme.shop.feature.order;

/**
 * The answer of the OrderList route: {@code {"route":"OrderList","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
public record OrderListEnvelope(String route, OrderListVM vm) {

	public OrderListEnvelope(OrderListVM vm) {
		this("OrderList", vm);
	}
}
