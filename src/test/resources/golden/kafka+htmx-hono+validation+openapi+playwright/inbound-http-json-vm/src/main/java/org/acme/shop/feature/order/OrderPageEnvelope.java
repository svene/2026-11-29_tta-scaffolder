package org.acme.shop.feature.order;

/**
 * The answer of the OrderPage route: {@code {"route":"OrderPage","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
public record OrderPageEnvelope(String route, OrderPageVM vm) {

	public OrderPageEnvelope(OrderPageVM vm) {
		this("OrderPage", vm);
	}
}
