import {html} from "hono/html";
import {OrderFormVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, orderApi, nameUrl} from "../../cross/htmlrender/app/api";

type Errors = Partial<Record<keyof OrderFormVM, string>>;

/**
 * The OrderForm route. Submitting POSTs to OrderActionReceiver.submit, which publishes the order to Kafka:
 * - 204 + HX-Trigger OrderSubmitted: nothing is swapped; the wrapper re-fetches an empty form on the event.
 * - 400 + {route: OrderForm, vm}: the wrapper is replaced by this template rendered with the errors.
 */
export const OrderForm = (vm: OrderFormVM): HtmlResult => {
	const errors: Errors = vm.errors;
	return html`
		<div
			class="box"
			hx-get="${nameUrl("OrderForm")}"
			hx-trigger="${eventName("OrderSubmitted")} from:body"
			hx-swap="outerHTML"
		>
			<form hx-post="${orderApi.submit()}" hx-target="closest div.box" hx-swap="outerHTML">
				<div class="field">
					<label class="label" for="order-item">Item</label>
					<div class="control">
						<input id="order-item" class="input ${errors.item ? "is-danger" : ""}" type="text" name="item"
							value="${vm.item}">
					</div>
					${errors.item ? html`<p class="help is-danger">${errors.item}</p>` : ""}
				</div>
				<div class="field">
					<label class="label" for="order-quantity">Quantity</label>
					<div class="control">
						<input id="order-quantity" class="input ${errors.quantity ? "is-danger" : ""}" type="text"
							inputmode="numeric" name="quantity" value="${vm.quantity}">
					</div>
					${errors.quantity ? html`<p class="help is-danger">${errors.quantity}</p>` : ""}
				</div>
				<div class="field">
					<div class="control">
						<button type="submit" class="button is-primary">Send to kitchen</button>
					</div>
				</div>
			</form>
		</div>
	`;
};
