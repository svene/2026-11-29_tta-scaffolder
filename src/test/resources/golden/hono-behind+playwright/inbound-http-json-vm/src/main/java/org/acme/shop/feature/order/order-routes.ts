import {nameIdUrl, nameUrl} from "../../cross/htmlrender/app/api";
import {UiRouteName} from "../../cross/htmlrender/generated/types/vm-types";
import {RouteDefinition} from "../../cross/htmlrender/infra/route-types";
import {TableOrders} from "./table-orders";
import {OrderForm} from "./order-form";
import {TableOrderList} from "./table-order-list";
import {KitchenPage} from "./kitchen-page";
import {KitchenOrders} from "./kitchen-orders";

/**
 * The component routes of this slice, as its OrderUiReceiver serves them: the URL a template uses in `hx-get`,
 * and the template that renders the route's view model. routes.ts, outside the slices, joins them with the other slices'.
 */
export const orderRoutes = {
	TableOrders: {url: (table: number) => nameIdUrl("TableOrders", table), render: TableOrders},
	OrderForm: {url: (table: number) => nameIdUrl("OrderForm", table), render: OrderForm},
	TableOrderList: {url: (table: number) => nameIdUrl("TableOrderList", table), render: TableOrderList},
	KitchenPage: {url: () => nameUrl("KitchenPage"), render: KitchenPage},
	KitchenOrders: {url: () => nameUrl("KitchenOrders"), render: KitchenOrders},
} satisfies Partial<Record<UiRouteName, RouteDefinition>>;
