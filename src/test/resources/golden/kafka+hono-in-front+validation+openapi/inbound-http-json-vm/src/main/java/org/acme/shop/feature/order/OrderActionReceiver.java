package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.HtmxHeaders;
import org.acme.shop.cross.problem.ProblemResponse;
import org.acme.shop.cross.validation.FieldViolation;
import org.acme.shop.cross.htmlrender.app.OrderActionContract;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

/**
 * The order slice's mutation, for the htmx UI: submits an order, which OrderHandler publishes to Kafka. The form's text
 * becomes an {@link Order} only through {@link Order#parse(String, String)}. A success is 204 plus an HX-Trigger event the
 * form re-fetches on; the order only shows up in the kitchen's list once it comes back from Kafka (OrderReceived, pushed
 * over server-sent events). Invalid input is a 400 problem details of type invalid-input from
 * ProblemResponse, one entry per violated field; nothing is swapped, and the form-problems extension shows each
 * violation on its field.
 * Path, verb, form fields and the HX-Trigger event come from OrderActionContract, generated from
 * inbound-http-json-vm.yaml. The Contract produces only problem details, so the browser's Accept for an Action
 * allows them (ui-hono's error-rules).
 */
public class OrderActionReceiver implements OrderActionContract {

	private static final Logger LOG = Logger.getLogger(OrderActionReceiver.class);

	@Inject
	OrderHandler orderHandler;

	@Override
	public Response submit(String item, String quantity) {
		LOG.infof("ORDER_FORM_RECEIVED item=%s quantity=%s", item, quantity);
		return switch (Order.parse(item, quantity)) {
			case Order order -> {
				orderHandler.submit(order);
				yield Response.noContent()
					.header(HtmxHeaders.HX_TRIGGER, UiEventName.OrderSubmitted.name())
					.build();
			}
			case ParsedOrder.Invalid invalid ->
				ProblemResponse.invalidInput(LOG, "ORDER_FORM_INVALID", FieldViolation.of(invalid.violations()));
		};
	}
}
