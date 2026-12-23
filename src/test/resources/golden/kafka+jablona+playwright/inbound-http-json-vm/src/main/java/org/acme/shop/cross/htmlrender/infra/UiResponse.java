package org.acme.shop.cross.htmlrender.infra;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * The JSON envelope every {@code /uiroute/*} endpoint returns:
 * {@code {"route":"RestaurantPage","vm":{…}}}.
 * <p>
 * The route name travels with the data, so {@link HtmlRenderFilter} knows which template to run on {@code vm}
 * for a caller that wants HTML.
 */
@RegisterForReflection
public record UiResponse(UiRoute route, Object vm) {
}
