import {html} from "hono/html";
import {RestaurantPageVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {ReservationForm} from "./reservation-form";
import {PendingBookings} from "./pending-bookings";
import {OccupiedTables} from "./occupied-tables";

/**
 * The RestaurantPage route: the reservation form and the requests still waiting, and below them the occupied tables,
 * each with its orders.
 */
export const RestaurantPage = (vm: RestaurantPageVM): HtmlResult => html`
	<h1 class="title">Restaurant</h1>
	<h2 class="subtitle">Table reservation</h2>
	<div class="columns">
		<div class="column is-half">${ReservationForm(vm.form)}</div>
		<div class="column is-half">${PendingBookings(vm.pending)}</div>
	</div>
	<h2 class="title is-4">Occupied tables</h2>
	${OccupiedTables(vm.occupied)}
`;

/** The page as a string, e.g. for a log line. */
export const restaurantPageText = (vm: RestaurantPageVM): string => String(RestaurantPage(vm));
