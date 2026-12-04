import {html} from "hono/html";
import {ExampleListVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {eventName, nameUrl} from "../../cross/htmlrender/app/api";

/** The ExampleList route. Re-fetches itself whenever an example was accepted (HX-Trigger of the accept action). */
export const ExampleList = (vm: ExampleListVM): HtmlResult => html`
	<div
		class="box content"
		hx-get="${nameUrl("ExampleList")}"
		hx-trigger="${eventName("ExampleAccepted")} from:body"
		hx-swap="outerHTML"
	>
		${vm.items.length
			? html`<ul>${vm.items.map((item) => html`<li>${item.count} x ${item.name}</li>`)}</ul>`
			: html`<p class="has-text-grey">No examples yet.</p>`}
	</div>
`;
