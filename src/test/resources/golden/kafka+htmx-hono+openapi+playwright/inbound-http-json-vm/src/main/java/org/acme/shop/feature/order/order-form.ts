import {html} from "hono/html";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {attrs} from "../../cross/htmlrender/infra/attrs";
import {action, eventName, field, nameUrl, VmOf} from "../../cross/htmlrender/infra/spec";

/**
 * The OrderForm route. The inputs carry the Field constraints (`type` too), so the browser blocks a submit it can tell
 * is invalid. Submitting POSTs to OrderActionReceiver.submit (`POST /orders` in the spec), which publishes the order to
 * Kafka; nothing is swapped (`hx-swap="none"`):
 * - 204 + HX-Trigger OrderSubmitted: the wrapper re-fetches an empty form on the event.
 * - 400 problem details: the form-problems extension shows each violation on its field, any other text in
 *   `[data-form-problems]`. The input stays as typed.
 */
export const OrderForm = (vm: VmOf<"OrderForm">): HtmlResult => html`
	<div
		class="box"
		hx-get="${nameUrl("OrderForm")}"
		hx-trigger="${eventName("OrderSubmitted")} from:body"
		hx-swap="outerHTML"
	>
		<form hx-post="${action.post("/orders")}" hx-swap="none">
			<div class="field">
				<label class="label" for="order-item">Meal or beverage</label>
				<div class="control">
					<input id="order-item" class="input" name="${field("post", "/orders", "item")}" ${attrs(vm.constraints.item)}>
				</div>
			</div>
			<div class="field">
				<label class="label" for="order-quantity">Quantity</label>
				<div class="control">
					<input id="order-quantity" class="input" name="${field("post", "/orders", "quantity")}" ${attrs(vm.constraints.quantity)}>
				</div>
			</div>
			<p class="help is-danger" data-form-problems></p>
			<div class="field">
				<div class="control">
					<button type="submit" class="button is-primary">Send to kitchen</button>
				</div>
			</div>
		</form>
	</div>
`;
