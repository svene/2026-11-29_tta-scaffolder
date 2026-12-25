import {UiRouteName} from "./cross/htmlrender/generated/types/vm-types";
import {RouteDefinition} from "./cross/htmlrender/infra/route-types";
import {orderRoutes} from "./feature/order/order-routes";
import {reservationRoutes} from "./feature/reservation/reservation-routes";

/**
 * Every component route, joined from the route tables of the feature slices. It lies outside the slices, since no slice
 * may depend on all features; for the same reason no slice imports it.
 *
 * `satisfies Record<UiRouteName, RouteDefinition>` checks the keys against the Java UiRouteName enum (generated into
 * vm-types.d.ts), so a missing route breaks `tsc --noEmit`.
 */
export const routes = {
	...reservationRoutes,
	...orderRoutes,
} satisfies Record<UiRouteName, RouteDefinition>;
