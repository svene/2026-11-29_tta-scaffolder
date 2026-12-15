import {html} from "hono/html";
import {KitchenOrdersVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, nameUrl} from "../../cross/htmlrender/app/api";

/**
 * The KitchenOrders route: every order with its table and status. Re-fetches itself when an order was placed
 * (HX-Trigger of the place action) and when the kitchen received one (OrderReceived, pushed over server-sent events;
 * js/ui-events.js turns it into an event on document.body). The two can come close together: `hx-sync="this:replace"`
 * lets the later re-fetch replace the earlier one, instead of queueing behind it for an element its swap has replaced.
 */
export const KitchenOrders = (vm: KitchenOrdersVM): HtmlResult => html`
	<div
		id="kitchen-orders"
		class="box"
		hx-get="${nameUrl("KitchenOrders")}"
		hx-trigger="${eventName("OrderPlaced")} from:body, ${eventName("OrderReceived")} from:body"
		hx-swap="outerHTML"
		hx-sync="this:replace"
	>
		${vm.items.length
			? html`
				<table class="table is-fullwidth is-striped">
					<thead><tr><th>Table</th><th>Order</th><th>Status</th></tr></thead>
					<tbody>
						${vm.items.map((line) => html`
							<tr id="kitchen-order-${line.id}"><td>${line.table}</td><td>${line.quantity}× ${line.item}</td><td>${line.status}</td></tr>
						`)}
					</tbody>
				</table>
			`
			: html`<p class="has-text-grey">No orders yet.</p>`}
	</div>
`;
