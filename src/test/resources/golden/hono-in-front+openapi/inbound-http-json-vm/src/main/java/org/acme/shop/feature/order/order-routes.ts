import {RouteDefinition} from "../../cross/htmlrender/infra/route-types";
import {nameUrl, UiRouteName, VmOf} from "../../cross/htmlrender/infra/spec";
import {TableOrders} from "./table-orders";
import {OrderForm} from "./order-form";
import {TableOrderList} from "./table-order-list";
import {KitchenPage} from "./kitchen-page";
import {KitchenOrders} from "./kitchen-orders";

/**
 * The component routes of this slice, as its OrderUiReceiver serves them: the URL a template uses in `hx-get`,
 * and the template that renders the route's view model. routes.ts, outside the slices, joins them with the other slices'.
 * `{[R in UiRouteName]?: …}` checks each template against its route's view model in the spec.
 */
export const orderRoutes = {
	TableOrders: {url: (table: number) => nameUrl("TableOrders", {id: table}), render: TableOrders},
	OrderForm: {url: (table: number) => nameUrl("OrderForm", {id: table}), render: OrderForm},
	TableOrderList: {url: (table: number) => nameUrl("TableOrderList", {id: table}), render: TableOrderList},
	KitchenPage: {url: () => nameUrl("KitchenPage"), render: KitchenPage},
	KitchenOrders: {url: () => nameUrl("KitchenOrders"), render: KitchenOrders},
} satisfies {[R in UiRouteName]?: RouteDefinition & {render: (vm: VmOf<R>) => unknown}};
