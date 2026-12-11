package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.HtmxHeaders;
import org.acme.shop.cross.problem.ProblemResponse;
import org.acme.shop.cross.validation.FieldViolation;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

/**
 * The order slice's mutation, for the htmx UI: submits an order, which OrderHandler publishes to Kafka. The form's text
 * becomes an {@link Order} only through {@link Order#parse(String, String)}. A success is 204 plus an HX-Trigger event the
 * form re-fetches on; the order only shows up in the kitchen's list once it comes back from Kafka (OrderReceived, pushed
 * over server-sent events). Invalid input is a 400 problem details of type invalid-input from
 * ProblemResponse, one entry per violated field; nothing is swapped, and the form-problems extension shows each
 * violation on its field.
 */
@Path("/orders")
public class OrderActionReceiver {

	private static final Logger LOG = Logger.getLogger(OrderActionReceiver.class);

	@Inject
	OrderHandler orderHandler;

	@POST
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	// No @Produces: the browser's Accept (htmx sends text/html) reaches this method unchanged through the Front
	// server, and the answer is a 204 or problem details whose media type ProblemResponse sets itself.
	public Response submit(@FormParam("item") String item, @FormParam("quantity") String quantity) {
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
