package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.UiRouteName;
import org.acme.shop.cross.htmlrender.infra.UiRouteSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.MultivaluedMap;

import java.util.Map;
import java.util.function.Function;

/** The order slice's component routes: each builds the view model its template renders. Read only. */
@ApplicationScoped
public class OrderUiReceiver implements UiRouteSource {

	@Inject
	OrderHandler orderHandler;

	@Override
	public Map<UiRouteName, Function<MultivaluedMap<String, String>, Object>> routes() {
		return Map.of(
			UiRouteName.OrderPage, query -> new OrderPageVM(list(), OrderFormVM.empty()),
			UiRouteName.OrderList, query -> list(),
			UiRouteName.OrderForm, query -> OrderFormVM.empty());
	}

	private OrderListVM list() {
		return OrderListVM.of(orderHandler.received());
	}
}
