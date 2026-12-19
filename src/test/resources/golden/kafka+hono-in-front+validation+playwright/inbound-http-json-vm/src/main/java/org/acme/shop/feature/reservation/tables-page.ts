import {html} from "hono/html";
import {BookingRowVM, TablesPageVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {formatDate, formatNumber} from "../../cross/htmlrender/infra/i18n";
import {guestsText, tableText} from "./reservation-texts";

/** The TablesPage route: the five tables with who sits there, and every reservation request with what became of it. */
export const TablesPage = (vm: TablesPageVM): HtmlResult => html`
	<h1 class="title">Tables</h1>
	<div class="columns">
		<div class="column is-half">
			<h2 class="title is-4">Tables</h2>
			<ul id="tables" class="box">
				${vm.tables.map((table) => html`<li id="tables-row-${table.number}">${tableText(table)}</li>`)}
			</ul>
		</div>
		<div class="column is-half">
			<h2 class="title is-4">Reservations</h2>
			${vm.history.length
				? html`
					<table id="reservation-history" class="table is-fullwidth is-striped">
						<thead><tr><th>Requested</th><th>Reservation</th></tr></thead>
						<tbody>
							${vm.history.map((row) => html`<tr><td>${timeText(row.requestedAt)}</td><td>${historyText(row)}</td></tr>`)}
						</tbody>
					</table>
				`
				: html`<p class="has-text-grey">No reservations yet.</p>`}
		</div>
	</div>
`;

/** The time of day, "7:04:12 PM". */
const timeText = (iso: string): string => formatDate(iso, {timeStyle: "medium"});

/** What became of a request. The status says which of the nullable fields are there (see BookingRowVM.java). */
const historyText = (row: BookingRowVM): string => {
	const guests = guestsText(row.name, row.persons);
	switch (row.status) {
		case "pending":
			return `${guests}: waiting`;
		case "confirmed":
			return `${guests}: table ${formatNumber(row.table!)} since ${timeText(row.decidedAt!)}`;
		case "declined":
			return `${guests}: declined at ${timeText(row.decidedAt!)}, no table free`;
		default:
			return `${guests}: table ${formatNumber(row.table!)}, ${timeText(row.decidedAt!)} to ${timeText(row.endedAt!)}`;
	}
};
