import {html} from "hono/html";
import {VmOf} from "../../cross/htmlrender/infra/spec";
import {HtmlResult} from "../../cross/htmlrender/infra/route-types";
import {OrderForm} from "./order-form";
import {TableOrderList} from "./table-order-list";

/** The TableOrders route: one table's order form and its orders, composed of the two components. */
export const TableOrders = (vm: VmOf<"TableOrders">): HtmlResult => html`
	<div id="table-orders-${vm.table}" class="columns">
		<div class="column">${OrderForm(vm.form)}</div>
		<div class="column">${TableOrderList(vm.list)}</div>
	</div>
`;
