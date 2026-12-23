package org.acme.shop.cross.htmlrender.infra;

import java.util.Map;

/**
 * Implemented by each feature's {@code *UiReceiver}: the routes it serves, each with its view model and
 * its template. {@link UiRouteReceiver} collects them into one table.
 */
public interface UiRouteSource {

    Map<? extends UiRoute, UiComponent<?>> routes();
}
