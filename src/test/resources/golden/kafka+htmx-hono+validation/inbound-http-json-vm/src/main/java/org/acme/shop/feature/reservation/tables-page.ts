import {html} from "hono/html";
import {TablesPageVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";

/** The TablesPage route: the five tables with who sits there, and every reservation request with what became of it. */
export const TablesPage = (vm: TablesPageVM): HtmlResult => html`
	<h1 class="title">Tables</h1>
	<div class="columns">
		<div class="column is-half">
			<h2 class="title is-4">Tables</h2>
			<ul id="tables" class="box">
				${vm.tables.map((table) => html`<li id="tables-row-${table.number}">${table.text}</li>`)}
			</ul>
		</div>
		<div class="column is-half">
			<h2 class="title is-4">Reservations</h2>
			${vm.history.length
				? html`
					<table id="reservation-history" class="table is-fullwidth is-striped">
						<thead><tr><th>Requested</th><th>Reservation</th></tr></thead>
						<tbody>
							${vm.history.map((row) => html`<tr><td>${row.time}</td><td>${row.text}</td></tr>`)}
						</tbody>
					</table>
				`
				: html`<p class="has-text-grey">No reservations yet.</p>`}
		</div>
	</div>
`;
