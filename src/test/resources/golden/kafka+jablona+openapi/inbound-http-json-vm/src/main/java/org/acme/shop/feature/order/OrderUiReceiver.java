package org.acme.shop.feature.order;

import org.acme.shop.cross.table.TableHandler;
import org.acme.shop.cross.table.UnknownTable;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;

/**
 * The order slice's Component routes: each answers its route's Envelope, the view model its template renders.
 * Its Page URL answers a page envelope, the Envelopes of the page's Component routes.
 * Read only. TableOrders, OrderForm and TableOrderList name their table with the query parameter {@code id}; an
 * unknown table is a 404. Paths, verbs, parameters and media types come from OrderUiContract, generated from
 * inbound-http-json-vm.yaml.
 */
@RunOnVirtualThread
public class OrderUiReceiver implements OrderUiContract {

	@Inject
	OrderHandler orderHandler;

	@Inject
	TableHandler tableHandler;

	@Override
	public Response tableOrders(Integer id) {
		return Response.ok(new TableOrdersEnvelope(tableOrders(table(id)))).build();
	}

	@Override
	public Response orderForm(Integer id) {
		return Response.ok(new OrderFormEnvelope(OrderFormVM.of(table(id)))).build();
	}

	@Override
	public Response tableOrderList(Integer id) {
		return Response.ok(new TableOrderListEnvelope(list(table(id)))).build();
	}

	@Override
	public Response kitchenPage() {
		return Response.ok(new KitchenPageEnvelope(new KitchenPageVM(kitchen()))).build();
	}

	@Override
	public Response kitchenOrders() {
		return Response.ok(new KitchenOrdersEnvelope(kitchen())).build();
	}

	@Override
	public Response kitchenUiPage() {
		return Response.ok(new KitchenUiPage(new KitchenPageEnvelope(new KitchenPageVM(kitchen())))).build();
	}

	/** The number of an existing table; anything else is a 404. */
	private int table(Integer number) {
		if (number == null) {
			throw new NotFoundException("No such table");
		}
		return table(number.intValue());
	}

	private int table(int number) {
		try {
			return tableHandler.table(number).table().number();
		} catch (UnknownTable e) {
			throw new NotFoundException("No such table: " + number);
		}
	}

	private TableOrdersVM tableOrders(int table) {
		return new TableOrdersVM(table, OrderFormVM.of(table), list(table));
	}

	private TableOrderListVM list(int table) {
		return TableOrderListVM.of(table, orderHandler.orders(table));
	}

	private KitchenOrdersVM kitchen() {
		return KitchenOrdersVM.of(orderHandler.orders());
	}
}
