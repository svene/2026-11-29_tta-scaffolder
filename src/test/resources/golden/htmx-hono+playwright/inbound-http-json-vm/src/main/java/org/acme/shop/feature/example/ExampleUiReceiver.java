package org.acme.shop.feature.example;

import org.acme.shop.cross.htmlrender.app.UiRouteName;
import org.acme.shop.cross.htmlrender.infra.UiRouteSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.MultivaluedMap;

import java.util.Map;
import java.util.function.Function;

/** The example slice's component routes: each builds the view model its template renders. Read only. */
@ApplicationScoped
public class ExampleUiReceiver implements UiRouteSource {

	@Inject
	ExampleHandler exampleHandler;

	@Override
	public Map<UiRouteName, Function<MultivaluedMap<String, String>, Object>> routes() {
		return Map.of(
			UiRouteName.ExamplePage, query -> new ExamplePageVM(list(), ExampleFormVM.empty()),
			UiRouteName.ExampleList, query -> list(),
			UiRouteName.ExampleForm, query -> ExampleFormVM.empty());
	}

	private ExampleListVM list() {
		return ExampleListVM.of(exampleHandler.accepted());
	}
}
