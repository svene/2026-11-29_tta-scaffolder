package org.acme.shop.feature.reservation;

import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.UiPageEnvelope;

import java.util.List;

/**
 * The page envelope of the Tables page: {@code {"page":"Tables","parts":[{"route":"TablesPage","vm":{…}}]}}. The
 * parts are the Envelopes of its Component routes, in order; the spec has a schema for each position, Java has no type
 * for that, so the constructor takes them typed.
 */
@RegisterForReflection
public record TablesUiPage(String page, List<Object> parts) implements UiPageEnvelope {

	public TablesUiPage(TablesPageEnvelope tablesPage) {
		this("Tables", List.of(tablesPage));
	}
}
