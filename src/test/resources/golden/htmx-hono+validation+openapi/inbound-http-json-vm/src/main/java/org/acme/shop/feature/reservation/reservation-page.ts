import {html} from "hono/html";
import {VmOf} from "../../cross/htmlrender/infra/spec";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {ReservationList} from "./reservation-list";
import {ReservationForm} from "./reservation-form";

/** The ReservationPage route: the whole page, composed of the two components. */
export const ReservationPage = (vm: VmOf<"ReservationPage">): HtmlResult => html`
	<h1 class="title">Reservations</h1>
	<div class="columns">
		<div class="column is-half">${ReservationForm(vm.form)}</div>
		<div class="column is-half">${ReservationList(vm.list)}</div>
	</div>
`;
