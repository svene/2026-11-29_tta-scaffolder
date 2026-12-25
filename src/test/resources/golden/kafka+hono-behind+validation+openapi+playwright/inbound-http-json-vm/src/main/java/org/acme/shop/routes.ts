import {RouteDefinition} from "./cross/htmlrender/infra/route-types";
import {UiRouteName} from "./cross/htmlrender/infra/spec";
import {orderRoutes} from "./feature/order/order-routes";
import {reservationRoutes} from "./feature/reservation/reservation-routes";

/**
 * Every component route, joined from the route tables of the feature slices. It lies outside the slices, since no slice
 * may depend on all features; for the same reason no slice imports it.
 *
 * `satisfies Record<UiRouteName, RouteDefinition>` checks the keys against the route names of the spec
 * (inbound-http-json-vm.yaml, the `route` consts of the Envelopes), so a missing route breaks the type check.
 */
export const routes = {
	...reservationRoutes,
	...orderRoutes,
} satisfies Record<UiRouteName, RouteDefinition>;
