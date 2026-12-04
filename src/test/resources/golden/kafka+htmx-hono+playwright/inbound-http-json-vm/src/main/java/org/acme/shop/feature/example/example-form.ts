import {html} from "hono/html";
import {ExampleFormVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, exampleApi, nameUrl} from "../../cross/htmlrender/app/api";

type Errors = Partial<Record<keyof ExampleFormVM, string>>;

/**
 * The ExampleForm route. Submitting POSTs to ExampleActionReceiver.accept:
 * - 204 + HX-Trigger ExampleAccepted: nothing is swapped; the wrapper re-fetches an empty form on the event.
 * - 400 + {route: ExampleForm, vm}: the wrapper is replaced by this template rendered with the errors.
 */
export const ExampleForm = (vm: ExampleFormVM): HtmlResult => {
	const errors: Errors = vm.errors;
	return html`
		<div
			class="box"
			hx-get="${nameUrl("ExampleForm")}"
			hx-trigger="${eventName("ExampleAccepted")} from:body"
			hx-swap="outerHTML"
		>
			<form hx-post="${exampleApi.accept()}" hx-target="closest div.box" hx-swap="outerHTML">
				<div class="field">
					<label class="label" for="example-name">Name</label>
					<div class="control">
						<input id="example-name" class="input ${errors.name ? "is-danger" : ""}" type="text" name="name"
							value="${vm.name}">
					</div>
					${errors.name ? html`<p class="help is-danger">${errors.name}</p>` : ""}
				</div>
				<div class="field">
					<label class="label" for="example-count">Count</label>
					<div class="control">
						<input id="example-count" class="input ${errors.count ? "is-danger" : ""}" type="text"
							inputmode="numeric" name="count" value="${vm.count}">
					</div>
					${errors.count ? html`<p class="help is-danger">${errors.count}</p>` : ""}
				</div>
				<div class="field">
					<div class="control">
						<button type="submit" class="button is-primary">Add</button>
					</div>
				</div>
			</form>
		</div>
	`;
};
