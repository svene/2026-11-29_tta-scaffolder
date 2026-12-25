import {nameIdUrl, nameUrl} from "../../cross/htmlrender/app/api";
import {UiRouteName} from "../../cross/htmlrender/generated/types/vm-types";
import {RouteDefinition} from "../../cross/htmlrender/infra/route-types";
import {RestaurantPage} from "./restaurant-page";
import {ReservationForm} from "./reservation-form";
import {PendingBookings} from "./pending-bookings";
import {PendingBooking} from "./pending-booking";
import {OccupiedTables} from "./occupied-tables";
import {TablesPage} from "./tables-page";

/**
 * The component routes of this slice, as its ReservationUiReceiver serves them: the URL a template uses in `hx-get`,
 * and the template that renders the route's view model. routes.ts, outside the slices, joins them with the other slices'.
 */
export const reservationRoutes = {
	RestaurantPage: {url: () => nameUrl("RestaurantPage"), render: RestaurantPage},
	ReservationForm: {url: () => nameUrl("ReservationForm"), render: ReservationForm},
	PendingBookings: {url: () => nameUrl("PendingBookings"), render: PendingBookings},
	PendingBooking: {url: (id: number) => nameIdUrl("PendingBooking", id), render: PendingBooking},
	OccupiedTables: {url: () => nameUrl("OccupiedTables"), render: OccupiedTables},
	TablesPage: {url: () => nameUrl("TablesPage"), render: TablesPage},
} satisfies Partial<Record<UiRouteName, RouteDefinition>>;
