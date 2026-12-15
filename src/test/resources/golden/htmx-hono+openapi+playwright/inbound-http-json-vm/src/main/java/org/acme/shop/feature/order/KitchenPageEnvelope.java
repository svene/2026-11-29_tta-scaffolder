package org.acme.shop.feature.order;

/**
 * The answer of the KitchenPage route: {@code {"route":"KitchenPage","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
public record KitchenPageEnvelope(String route, KitchenPageVM vm) {

	public KitchenPageEnvelope(KitchenPageVM vm) {
		this("KitchenPage", vm);
	}
}
