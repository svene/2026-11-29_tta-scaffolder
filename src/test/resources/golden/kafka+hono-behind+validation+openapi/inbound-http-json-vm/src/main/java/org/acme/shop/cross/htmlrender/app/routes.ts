import {RouteDefinition} from "../infra/route-types";
import {nameUrl, UiRouteName, VmOf} from "../infra/spec";
import {RestaurantPage} from "../../../feature/reservation/restaurant-page";
import {ReservationForm} from "../../../feature/reservation/reservation-form";
import {PendingBookings} from "../../../feature/reservation/pending-bookings";
import {PendingBooking} from "../../../feature/reservation/pending-booking";
import {OccupiedTables} from "../../../feature/reservation/occupied-tables";
import {TablesPage} from "../../../feature/reservation/tables-page";
import {TableOrders} from "../../../feature/order/table-orders";
import {OrderForm} from "../../../feature/order/order-form";
import {TableOrderList} from "../../../feature/order/table-order-list";
import {KitchenPage} from "../../../feature/order/kitchen-page";
import {KitchenOrders} from "../../../feature/order/kitchen-orders";

/**
 * Every component route: the URL a template uses in `hx-get`, and the template that renders the route's view model.
 *
 * `satisfies Record<UiRouteName, RouteDefinition>` checks the keys against the route names of the spec
 * (inbound-http-json-vm.yaml, the `route` consts of the Envelopes), so a missing or misspelled route breaks the type
 * check. `{[R in UiRouteName]: …}` checks each template against its route's view model.
 */
export const routes = {
	RestaurantPage: {url: () => nameUrl("RestaurantPage"), render: RestaurantPage},
	ReservationForm: {url: () => nameUrl("ReservationForm"), render: ReservationForm},
	PendingBookings: {url: () => nameUrl("PendingBookings"), render: PendingBookings},
	PendingBooking: {url: (id: number) => nameUrl("PendingBooking", {id}), render: PendingBooking},
	OccupiedTables: {url: () => nameUrl("OccupiedTables"), render: OccupiedTables},
	TablesPage: {url: () => nameUrl("TablesPage"), render: TablesPage},
	TableOrders: {url: (table: number) => nameUrl("TableOrders", {id: table}), render: TableOrders},
	OrderForm: {url: (table: number) => nameUrl("OrderForm", {id: table}), render: OrderForm},
	TableOrderList: {url: (table: number) => nameUrl("TableOrderList", {id: table}), render: TableOrderList},
	KitchenPage: {url: () => nameUrl("KitchenPage"), render: KitchenPage},
	KitchenOrders: {url: () => nameUrl("KitchenOrders"), render: KitchenOrders},
} satisfies Record<UiRouteName, RouteDefinition> & {[R in UiRouteName]: {render: (vm: VmOf<R>) => unknown}};
