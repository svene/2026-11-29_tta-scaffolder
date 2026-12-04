import {html} from "hono/html";
import {ReservationFormVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, reservationApi, nameUrl} from "../../cross/htmlrender/app/api";

type Errors = Partial<Record<keyof ReservationFormVM, string>>;

/**
 * The ReservationForm route. Submitting POSTs to ReservationActionReceiver.accept:
 * - 204 + HX-Trigger ReservationAccepted: nothing is swapped; the wrapper re-fetches an empty form on the event.
 * - 400 + {route: ReservationForm, vm}: the wrapper is replaced by this template rendered with the errors.
 */
export const ReservationForm = (vm: ReservationFormVM): HtmlResult => {
	const errors: Errors = vm.errors;
	return html`
		<div
			class="box"
			hx-get="${nameUrl("ReservationForm")}"
			hx-trigger="${eventName("ReservationAccepted")} from:body"
			hx-swap="outerHTML"
		>
			<form hx-post="${reservationApi.accept()}" hx-target="closest div.box" hx-swap="outerHTML">
				<div class="field">
					<label class="label" for="reservation-name">Name</label>
					<div class="control">
						<input id="reservation-name" class="input ${errors.name ? "is-danger" : ""}" type="text" name="name"
							value="${vm.name}">
					</div>
					${errors.name ? html`<p class="help is-danger">${errors.name}</p>` : ""}
				</div>
				<div class="field">
					<label class="label" for="reservation-persons">Persons</label>
					<div class="control">
						<input id="reservation-persons" class="input ${errors.persons ? "is-danger" : ""}" type="text"
							inputmode="numeric" name="persons" value="${vm.persons}">
					</div>
					${errors.persons ? html`<p class="help is-danger">${errors.persons}</p>` : ""}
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
