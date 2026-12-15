import {html} from "hono/html";
import {KitchenOrdersVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, nameUrl} from "../../cross/htmlrender/app/api";

/**
 * The KitchenOrders route: every order with its table and status. Re-fetches itself when an order was placed
 * (HX-Trigger of the place action).
 */
export const KitchenOrders = (vm: KitchenOrdersVM): HtmlResult => html`
	<div
		id="kitchen-orders"
		class="box"
		hx-get="${nameUrl("KitchenOrders")}"
		hx-trigger="${eventName("OrderPlaced")} from:body"
		hx-swap="outerHTML"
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
