package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the TablesPage route: {@code {"route":"TablesPage","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record TablesPageEnvelope(String route, TablesPageVM vm) {

	public TablesPageEnvelope(TablesPageVM vm) {
		this("TablesPage", vm);
	}
}
