package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.HtmxHeaders;
import org.acme.shop.cross.problem.ProblemResponse;
import org.acme.shop.cross.validation.FieldViolation;
import org.acme.shop.cross.htmlrender.app.OrderActionContract;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * The order slice's mutation, for the htmx UI: submits an order, which OrderHandler publishes to Kafka. A success is 204
 * plus an HX-Trigger event the form re-fetches on; the order only shows up in the kitchen's list once it comes back from
 * Kafka (OrderReceived, pushed over server-sent events). Invalid input is a 400 with problem details of the type
 * {@code invalid-input} from {@link ProblemResponse}; the browser's form-problems extension shows each violation on its
 * field, and nothing is swapped. A Business rule would answer its own problem type, a 409, the same way.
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
		List<FieldViolation> violations = validate(item, quantity);
		if (!violations.isEmpty()) {
			return ProblemResponse.invalidInput(LOG, "ORDER_FORM_INVALID", violations);
		}
		orderHandler.submit(new Order(item, Integer.parseInt(quantity.strip())));
		return Response.noContent()
			.header(HtmxHeaders.HX_TRIGGER, UiEventName.OrderSubmitted.name())
			.build();
	}

	/**
	 * A demo check on plain Strings; empty means valid. The validation Technique replaces it with Order.parse(); a real
	 * feature's form parses its input into a domain value the same way.
	 */
	static List<FieldViolation> validate(String item, String quantity) {
		List<FieldViolation> violations = new ArrayList<>();
		if (item == null || item.isBlank()) {
			violations.add(new FieldViolation(List.of("item"), "must not be blank"));
		}
		String text = quantity == null ? "" : quantity.strip();
		if (text.isEmpty()) {
			violations.add(new FieldViolation(List.of("quantity"), "must not be blank"));
		} else if (!text.matches("[+-]?\\d{1,9}")) {
			violations.add(new FieldViolation(List.of("quantity"), "must be a number"));
		} else if (Integer.parseInt(text) <= 0) {
			violations.add(new FieldViolation(List.of("quantity"), "must be greater than 0"));
		}
		return violations;
	}
}
