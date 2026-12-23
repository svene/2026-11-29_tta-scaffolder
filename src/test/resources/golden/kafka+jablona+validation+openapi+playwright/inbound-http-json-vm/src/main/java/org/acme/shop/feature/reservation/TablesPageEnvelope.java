package org.acme.shop.feature.reservation;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the TablesPage route: {@code {"route":"TablesPage","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record TablesPageEnvelope(String route, TablesPageVM vm) implements UiEnvelope {

	public TablesPageEnvelope(TablesPageVM vm) {
		this("TablesPage", vm);
	}

	@Override
	public Html render() {
		return TablesPage.render(vm);
	}
}
