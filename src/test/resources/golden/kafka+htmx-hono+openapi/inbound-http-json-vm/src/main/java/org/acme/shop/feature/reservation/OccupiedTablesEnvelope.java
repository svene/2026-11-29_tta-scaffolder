package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The answer of the OccupiedTables route: {@code {"route":"OccupiedTables","vm":{…}}}. Its schema in
 * inbound-http-json-vm.yaml fixes {@code route} with a {@code const}; the browser picks the template by it.
 */
@RegisterForReflection
public record OccupiedTablesEnvelope(String route, OccupiedTablesVM vm) {

	public OccupiedTablesEnvelope(OccupiedTablesVM vm) {
		this("OccupiedTables", vm);
	}
}
