package org.acme.shop.cross.htmlrender.infra;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The JSON envelope every {@code /uiroute/*} endpoint returns:
 * {@code {"route":"RestaurantPage","vm":{…}}}.
 * <p>
 * The route name travels with the data, so the Render server (ui-hono) knows which template to run on {@code vm}
 * without an extra header. Quarkus renders no HTML itself.
 */
@RegisterForReflection
public record UiResponse(UiRoute route, Object vm) {
}
