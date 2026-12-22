import {html} from "hono/html";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {attrs} from "../../cross/htmlrender/infra/attrs";
import {t} from "../../cross/htmlrender/infra/i18n";
import {action, eventName, field, nameUrl, VmOf} from "../../cross/htmlrender/infra/spec";

/**
 * The OrderForm route: one table's order form. The inputs carry the Field constraints (`type` too), so the browser
 * blocks a submit it can tell is invalid. Submitting POSTs to OrderActionReceiver.place
 * (`POST /tables/{number}/orders` in the spec); nothing is swapped (`hx-swap="none"`):
 * - 204 + HX-Trigger OrderPlaced: the wrapper re-fetches an empty form. htmx fires the event on the form, so it
 *   bubbles to this wrapper only; the other tables' forms keep what is typed in them.
 * - 400 or 409 problem details: the form-problems extension shows each violation on its field, any other text in
 *   `[data-form-problems]`. The input stays as typed.
 * The inputs carry the text of each validity state too (`vm.messages`, in the User's language), which the extension
 * makes the browser's message: a constraint the browser blocks reads as the server's violation would.
 */
export const OrderForm = (vm: VmOf<"OrderForm">): HtmlResult => html`
	<div
		class="block"
		hx-get="${nameUrl("OrderForm", {id: vm.table})}"
		hx-trigger="${eventName("OrderPlaced")}"
		hx-swap="outerHTML"
	>
		<form hx-post="${action.post("/tables/{number}/orders", {number: vm.table})}" hx-swap="none">
			<div class="field is-grouped">
				<div class="control is-expanded">
					<label class="label" for="order-item-${vm.table}">${t("order.form.item")}</label>
					<input id="order-item-${vm.table}" class="input" name="${field("post", "/tables/{number}/orders", "item")}" ${attrs(vm.constraints.item, vm.messages.item)}>
				</div>
				<div class="control">
					<label class="label" for="order-quantity-${vm.table}">${t("order.form.quantity")}</label>
					<input id="order-quantity-${vm.table}" class="input" name="${field("post", "/tables/{number}/orders", "quantity")}" ${attrs(vm.constraints.quantity, vm.messages.quantity)}>
				</div>
			</div>
			<p class="help is-danger" data-form-problems></p>
			<div class="field">
				<div class="control">
					<button type="submit" class="button is-primary">${t("order.form.submit")}</button>
				</div>
			</div>
		</form>
	</div>
`;
