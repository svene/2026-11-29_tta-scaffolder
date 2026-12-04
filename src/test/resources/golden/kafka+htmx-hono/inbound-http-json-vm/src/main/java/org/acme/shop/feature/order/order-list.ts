import {html} from "hono/html";
import {OrderListVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, nameUrl} from "../../cross/htmlrender/app/api";

/**
 * The OrderList route: the orders the kitchen received from Kafka. Re-fetches itself on OrderReceived, which the server
 * pushes over server-sent events (js/ui-events.js turns it into an event on document.body).
 */
export const OrderList = (vm: OrderListVM): HtmlResult => html`
	<div
		class="box content"
		hx-get="${nameUrl("OrderList")}"
		hx-trigger="${eventName("OrderReceived")} from:body"
		hx-swap="outerHTML"
	>
		<p class="has-text-weight-semibold">Kitchen: received orders</p>
		${vm.items.length
			? html`<ul>${vm.items.map((item) => html`<li>${item.item}: ${item.quantity}</li>`)}</ul>`
			: html`<p class="has-text-grey">No orders received yet.</p>`}
	</div>
`;
