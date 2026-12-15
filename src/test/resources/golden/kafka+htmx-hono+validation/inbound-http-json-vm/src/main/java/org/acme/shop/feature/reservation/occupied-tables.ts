import {html} from "hono/html";
import {OccupiedTablesVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, nameIdUrl, nameUrl, reservationApi} from "../../cross/htmlrender/app/api";

/**
 * The OccupiedTables route: each table somebody sits at, its guests on the left; on the right the table's orders (the
 * order slice's TableOrders route, loaded by name) and "Guests leave". Re-fetches itself when guests left (HX-Trigger
 * of the leave action); a confirmed request re-fetches it from its PendingBooking row.
 * "Guests leave" POSTs to ReservationActionReceiver.leave; nothing is swapped (`hx-swap="none"`):
 * - 204 + HX-Trigger GuestsLeft: this list re-fetches without the table.
 * - 409 problem details (nobody sits there any more): shown in `[data-form-problems]`.
 * Fetches again on `ChannelOpened` too (catch-up) with `hx-sync="this:queue last"`; the swap is `outerMorph`, which keeps
 * the element and with it the re-fetch waiting in its queue.
 */
export const OccupiedTables = (vm: OccupiedTablesVM): HtmlResult => html`
	<div
		id="occupied-tables"
		hx-get="${nameUrl("OccupiedTables")}"
		hx-trigger="${eventName("GuestsLeft")} from:body, ${eventName("ChannelOpened")} from:body"
		hx-swap="outerMorph"
		hx-sync="this:queue last"
	>
		${vm.items.length
			? vm.items.map((table) => html`
				<div id="table-${table.number}" class="box">
					<div class="columns">
						<div class="column is-one-third">
							<p class="has-text-weight-semibold">${table.text}</p>
						</div>
						<div class="column">
							<div hx-get="${nameIdUrl("TableOrders", table.number)}" hx-trigger="load" hx-swap="outerHTML"></div>
							<form hx-post="${reservationApi.leave(table.number)}" hx-swap="none">
								<p class="help is-danger" data-form-problems></p>
								<button type="submit" class="button is-light">Guests leave</button>
							</form>
						</div>
					</div>
				</div>
			`)
			: html`<p class="has-text-grey">No table is occupied.</p>`}
	</div>
`;
