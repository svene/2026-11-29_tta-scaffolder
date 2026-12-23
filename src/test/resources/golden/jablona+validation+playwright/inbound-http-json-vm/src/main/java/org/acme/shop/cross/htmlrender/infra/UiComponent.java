package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.jablona.Html;
import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.ws.rs.core.MultivaluedMap;

import java.util.function.Function;

/**
 * A component route's two halves: the function that builds the view model from the request's query parameters, and the
 * template that renders it. The compiler checks that they fit.
 */
@RegisterForReflection
public record UiComponent<VM>(Function<MultivaluedMap<String, String>, VM> viewModel, Function<VM, Html> template) {

	@SuppressWarnings("unchecked") // vm is of this component: it comes from viewModel
	Html render(Object vm) {
		return template.apply((VM) vm);
	}
}
