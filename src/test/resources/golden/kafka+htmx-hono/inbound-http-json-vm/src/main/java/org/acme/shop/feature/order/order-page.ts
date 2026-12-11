import {html} from "hono/html";
import {OrderPageVM} from "../../cross/htmlrender/generated/types/vm-types";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {OrderList} from "./order-list";
import {OrderForm} from "./order-form";

/** The OrderPage route: the order (meals and beverages) section, composed of the two components. */
export const OrderPage = (vm: OrderPageVM): HtmlResult => html`
	<h2 class="title mt-6">Order (meals and beverages)</h2>
	<div class="columns">
		<div class="column is-half">${OrderForm(vm.form)}</div>
		<div class="column is-half">${OrderList(vm.list)}</div>
	</div>
`;
