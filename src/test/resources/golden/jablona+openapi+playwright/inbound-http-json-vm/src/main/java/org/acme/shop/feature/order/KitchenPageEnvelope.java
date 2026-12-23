package org.acme.shop.feature.order;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the KitchenPage route: {@code {"route":"KitchenPage","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record KitchenPageEnvelope(String route, KitchenPageVM vm) implements UiEnvelope {

	public KitchenPageEnvelope(KitchenPageVM vm) {
		this("KitchenPage", vm);
	}

	@Override
	public Html render() {
		return KitchenPage.render(vm);
	}
}
