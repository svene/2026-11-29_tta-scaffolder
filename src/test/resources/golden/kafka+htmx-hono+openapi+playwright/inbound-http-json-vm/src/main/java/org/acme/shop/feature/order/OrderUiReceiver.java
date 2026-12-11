package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.OrderUiContract;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;

/**
 * The order slice's Component routes: each answers its route's Envelope, the view model its template renders.
 * Read only. Paths, verbs and media types come from OrderUiContract, generated from inbound-http-json-vm.yaml.
 */
public class OrderUiReceiver implements OrderUiContract {

	@Inject
	OrderHandler orderHandler;

	@Override
	public Response orderPage() {
		return Response.ok(new OrderPageEnvelope(new OrderPageVM(list(), OrderFormVM.EMPTY))).build();
	}

	@Override
	public Response orderList() {
		return Response.ok(new OrderListEnvelope(list())).build();
	}

	@Override
	public Response orderForm() {
		return Response.ok(new OrderFormEnvelope(OrderFormVM.EMPTY)).build();
	}

	private OrderListVM list() {
		return OrderListVM.of(orderHandler.received());
	}
}
