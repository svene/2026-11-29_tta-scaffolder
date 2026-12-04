package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.app.UiRouteName;
import org.acme.shop.cross.htmlrender.infra.FormErrors;
import org.acme.shop.cross.htmlrender.infra.HtmxHeaders;
import org.acme.shop.cross.htmlrender.infra.UiResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.Map;

/**
 * The order slice's mutation, for the htmx UI: submits an order, which OrderHandler publishes to Kafka. The form's text
 * becomes an {@link Order} only through {@link Order#parse(String, String)}. A success is 204 plus an HX-Trigger event the
 * form re-fetches on; the order only shows up in the kitchen's list once it comes back from Kafka (OrderReceived, pushed
 * over server-sent events). Invalid input is a 400 whose {route, vm} envelope re-renders the form with the submitted
 * values and their errors.
 */
@Path("/orders")
public class OrderActionReceiver {

	private static final Logger LOG = Logger.getLogger(OrderActionReceiver.class);

	@Inject
	OrderHandler orderHandler;

	@POST
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	@Produces(MediaType.APPLICATION_JSON)
	public Response submit(@FormParam("item") String item, @FormParam("quantity") String quantity) {
		LOG.infof("ORDER_FORM_RECEIVED item=%s quantity=%s", item, quantity);
		return switch (Order.parse(item, quantity)) {
			case Order order -> {
				orderHandler.submit(order);
				yield Response.noContent()
					.header(HtmxHeaders.HX_TRIGGER, UiEventName.OrderSubmitted.name())
					.build();
			}
			case ParsedOrder.Invalid invalid -> {
				Map<String, String> errors = FormErrors.of(invalid.violations());
				LOG.warnf("ORDER_FORM_INVALID %s", errors);
				var form = new OrderFormVM(item == null ? "" : item, quantity == null ? "" : quantity, errors);
				yield Response.status(Response.Status.BAD_REQUEST)
					.entity(new UiResponse(UiRouteName.OrderForm, form))
					.build();
			}
		};
	}
}
