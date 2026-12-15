import {html} from "hono/html";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, nameUrl, VmOf} from "../../cross/htmlrender/infra/spec";
import {PendingBooking} from "./pending-booking";

/**
 * The PendingBookings route: the requests the restaurant has not decided yet, each polling for its decision.
 * Re-fetches itself when a reservation was requested (HX-Trigger of the request action); a decided request is gone
 * from it then.
 */
export const PendingBookings = (vm: VmOf<"PendingBookings">): HtmlResult => html`
	<div
		id="pending-bookings"
		class="box"
		hx-get="${nameUrl("PendingBookings")}"
		hx-trigger="${eventName("ReservationRequested")} from:body"
		hx-swap="outerHTML"
	>
		${vm.items.length
			? vm.items.map((item) => PendingBooking(item))
			: html`<p class="has-text-grey">No requests waiting.</p>`}
	</div>
`;
