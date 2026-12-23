package org.acme.shop.feature.reservation;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiEnvelope;

/**
 * The answer of the OccupiedTables route: {@code {"route":"OccupiedTables","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}. {@link #render()} names the route's template.
 */
@RegisterForReflection
public record OccupiedTablesEnvelope(String route, OccupiedTablesVM vm) implements UiEnvelope {

	public OccupiedTablesEnvelope(OccupiedTablesVM vm) {
		this("OccupiedTables", vm);
	}

	@Override
	public Html render() {
		return OccupiedTables.render(vm);
	}
}
