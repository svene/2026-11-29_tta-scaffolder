package org.acme.shop.cross.htmlrender.infra;

import jakarta.ws.rs.core.UriBuilder;

/** The URL of an Action, for {@code hx-post} and the like, from the {@code @Path}s of its Contract, generated from the spec. */
public final class ActionUrl {

	private ActionUrl() {
	}

	/**
	 * {@code hx-post="${actionUrl(ReservationActionContract.class, "leave", vm.table())}"}. The method is a string, so
	 * javac does not see a misspelt one: {@code JablonaConventionsTest} does.
	 *
	 * @param parameters the values of the path's parameters, in their order
	 */
	public static String actionUrl(Class<?> contract, String method, Object... parameters) {
		UriBuilder url = UriBuilder.fromResource(contract);
		boolean hasPath = java.util.Arrays.stream(contract.getMethods())
			.anyMatch(each -> each.getName().equals(method) && each.isAnnotationPresent(jakarta.ws.rs.Path.class));
		return (hasPath ? url.path(contract, method) : url).build(parameters).toString();
	}
}
