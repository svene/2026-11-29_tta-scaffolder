package org.acme.shop.cross.htmlrender.infra;

import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.UriBuilder;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

/** The URL of an Action, for {@code hx-post} and the like, from the {@code @Path}s of its Receiver. */
public final class ActionUrl {

	private ActionUrl() {
	}

	/**
	 * {@code hx-post="${actionUrl(ReservationActionReceiver.class, "leave", vm.table())}"}. The method is a string, so
	 * javac does not see a misspelt one: {@code JablonaConventionsTest} does.
	 *
	 * @param parameters the values of the path's parameters, in their order
	 * @throws IllegalArgumentException if there is no such method, rather than a URL that leads elsewhere
	 */
	public static String actionUrl(Class<?> receiver, String method, Object... parameters) {
		UriBuilder url = UriBuilder.fromResource(receiver);
		List<Method> methods = Arrays.stream(receiver.getMethods()).filter(each -> each.getName().equals(method)).toList();
		if (methods.isEmpty()) {
			throw new IllegalArgumentException("No method " + method + " in " + receiver.getName()
				+ "; in a native image, is the class registered for reflection?");
		}
		boolean hasPath = methods.stream().anyMatch(each -> each.isAnnotationPresent(Path.class));
		return (hasPath ? url.path(receiver, method) : url).build(parameters).toString();
	}
}
