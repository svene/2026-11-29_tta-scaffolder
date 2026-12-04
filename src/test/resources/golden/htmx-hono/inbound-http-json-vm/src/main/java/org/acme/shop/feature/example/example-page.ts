import {html} from "hono/html";
import {ExamplePageVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {ExampleList} from "./example-list";
import {ExampleForm} from "./example-form";

/** The ExamplePage route: the whole page, composed of the two components. */
export const ExamplePage = (vm: ExamplePageVM): HtmlResult => html`
	<h1 class="title">Examples</h1>
	<div class="columns">
		<div class="column is-half">${ExampleForm(vm.form)}</div>
		<div class="column is-half">${ExampleList(vm.list)}</div>
	</div>
`;
