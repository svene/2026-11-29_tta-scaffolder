import {html} from "hono/html";
import {ReservationPageVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {ReservationList} from "./reservation-list";
import {ReservationForm} from "./reservation-form";

/** The ReservationPage route: the whole page, composed of the two components. */
export const ReservationPage = (vm: ReservationPageVM): HtmlResult => html`
	<h1 class="title">Reservations</h1>
	<div class="columns">
		<div class="column is-half">${ReservationForm(vm.form)}</div>
		<div class="column is-half">${ReservationList(vm.list)}</div>
	</div>
`;

/** The page as a string, e.g. for a log line. */
export const reservationPageText = (vm: ReservationPageVM): string => String(ReservationPage(vm));
