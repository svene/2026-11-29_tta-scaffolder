import {html} from "hono/html";
import {PendingBookingVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {nameIdUrl, nameUrl} from "../../cross/htmlrender/app/api";

/**
 * The PendingBooking route: one request, by its state.
 * - waiting: polls itself every 2 s, showing how long it waits.
 * - confirmed: no text; it re-fetches the occupied tables once, where the guests now show.
 * - declined: says no table was free; it stops polling, and the next re-fetch of the list drops it.
 */
export const PendingBooking = (vm: PendingBookingVM): HtmlResult => {
	switch (vm.state) {
		case "waiting":
			return html`
				<p
					id="pending-booking-${vm.id}"
					class="block"
					data-booking-state="waiting"
					hx-get="${nameIdUrl("PendingBooking", vm.id)}"
					hx-trigger="every 2s"
					hx-swap="outerHTML"
				>${vm.text}</p>
			`;
		case "confirmed":
			return html`
				<div
					id="pending-booking-${vm.id}"
					hidden
					data-booking-state="confirmed"
					hx-get="${nameUrl("OccupiedTables")}"
					hx-trigger="load"
					hx-target="#occupied-tables"
					hx-swap="outerHTML"
				></div>
			`;
		default:
			return html`
				<p id="pending-booking-${vm.id}" class="notification is-warning" data-booking-state="declined">${vm.text}</p>
			`;
	}
};
