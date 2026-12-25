import {RouteDefinition} from "../../cross/htmlrender/infra/route-types";
import {nameUrl, UiRouteName, VmOf} from "../../cross/htmlrender/infra/spec";
import {RestaurantPage} from "./restaurant-page";
import {ReservationForm} from "./reservation-form";
import {PendingBookings} from "./pending-bookings";
import {PendingBooking} from "./pending-booking";
import {OccupiedTables} from "./occupied-tables";
import {TablesPage} from "./tables-page";

/**
 * The component routes of this slice, as its ReservationUiReceiver serves them: the URL a template uses in `hx-get`,
 * and the template that renders the route's view model. routes.ts, outside the slices, joins them with the other slices'.
 * `{[R in UiRouteName]?: …}` checks each template against its route's view model in the spec.
 */
export const reservationRoutes = {
	RestaurantPage: {url: () => nameUrl("RestaurantPage"), render: RestaurantPage},
	ReservationForm: {url: () => nameUrl("ReservationForm"), render: ReservationForm},
	PendingBookings: {url: () => nameUrl("PendingBookings"), render: PendingBookings},
	PendingBooking: {url: (id: number) => nameUrl("PendingBooking", {id}), render: PendingBooking},
	OccupiedTables: {url: () => nameUrl("OccupiedTables"), render: OccupiedTables},
	TablesPage: {url: () => nameUrl("TablesPage"), render: TablesPage},
} satisfies {[R in UiRouteName]?: RouteDefinition & {render: (vm: VmOf<R>) => unknown}};
