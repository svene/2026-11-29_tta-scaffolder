import {html} from "hono/html";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {attrs} from "../../cross/htmlrender/infra/attrs";
import {t} from "../../cross/htmlrender/infra/i18n";
import {action, eventName, field, nameUrl, VmOf} from "../../cross/htmlrender/infra/spec";

/**
 * The ReservationForm route. The inputs carry the Field constraints (`type` too), so the browser blocks a submit it
 * can tell is invalid. Submitting POSTs to ReservationActionReceiver.request (`POST /reservations` in the spec);
 * nothing is swapped (`hx-swap="none"`):
 * - 204 + HX-Trigger ReservationAccepted: the wrapper re-fetches an empty form on the event, which bubbles up from the
 *   form. Not `from:body`: the event is pushed there too, and another page's request must not clear what is typed here.
 * - 400 problem details: the form-problems extension shows each violation on its field, any other text in
 *   `[data-form-problems]`. The input stays as typed.
 * The inputs carry the text of each validity state too (`vm.messages`, in the User's language), which the extension
 * makes the browser's message: a constraint the browser blocks reads as the server's violation would.
 */
export const ReservationForm = (vm: VmOf<"ReservationForm">): HtmlResult => html`
	<div
		class="box"
		hx-get="${nameUrl("ReservationForm")}"
		hx-trigger="${eventName("ReservationAccepted")}"
		hx-swap="outerHTML"
		hx-sync="this:queue last"
	>
		<form hx-post="${action.post("/reservations")}" hx-swap="none">
			<div class="field">
				<label class="label" for="reservation-name">${t("reservation.form.name")}</label>
				<div class="control">
					<input id="reservation-name" class="input" name="${field("post", "/reservations", "name")}" ${attrs(vm.constraints.name, vm.messages.name)}>
				</div>
			</div>
			<div class="field">
				<label class="label" for="reservation-persons">${t("reservation.form.persons")}</label>
				<div class="control">
					<input id="reservation-persons" class="input" name="${field("post", "/reservations", "persons")}" ${attrs(vm.constraints.persons, vm.messages.persons)}>
				</div>
			</div>
			<p class="help is-danger" data-form-problems></p>
			<div class="field">
				<div class="control">
					<button type="submit" class="button is-primary">${t("reservation.form.submit")}</button>
				</div>
			</div>
		</form>
	</div>
`;
