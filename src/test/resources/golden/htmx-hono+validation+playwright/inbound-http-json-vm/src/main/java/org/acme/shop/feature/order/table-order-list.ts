import {html} from "hono/html";
import {TableOrderListVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, nameIdUrl} from "../../cross/htmlrender/app/api";

/**
 * The TableOrderList route: one table's orders, "2× Pasta in the kitchen". Re-fetches itself when an order was placed
 * (HX-Trigger of the place action).
 */
export const TableOrderList = (vm: TableOrderListVM): HtmlResult => html`
	<div
		id="table-order-list-${vm.table}"
		class="block content"
		hx-get="${nameIdUrl("TableOrderList", vm.table)}"
		hx-trigger="${eventName("OrderPlaced")} from:body"
		hx-swap="outerHTML"
	>
		${vm.items.length
			? html`<ul>${vm.items.map((line) => html`<li>${line.quantity}× ${line.item} ${line.status}</li>`)}</ul>`
			: html`<p class="has-text-grey">No orders yet.</p>`}
	</div>
`;
