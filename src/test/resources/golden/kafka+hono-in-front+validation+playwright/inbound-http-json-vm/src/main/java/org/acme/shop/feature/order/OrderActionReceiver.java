package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.HtmxHeaders;
import org.acme.shop.cross.htmlrender.infra.UiEventsSSE;
import io.github.svene.tta.http.ProblemResponse;
import org.acme.shop.cross.problem.ActionProblem;
import org.acme.shop.cross.table.TableNotOccupied;
import org.acme.shop.cross.table.UnknownTable;
import io.github.svene.tta.validation.FieldViolation;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.Map;

/**
 * The order slice's mutation, for the htmx UI: the guests at a table order a meal or a beverage, which OrderHandler
 * publishes to Kafka; the kitchen has it once it comes back (OrderReceived, pushed over server-sent events).
 * The form's text becomes an {@link Order} only through {@link Order#parse(String, String)}.
 * A success is 204 plus an HX-Trigger event the table's form and the order lists re-fetch on. The form is checked
 * first: invalid input is a 400 with problem details of the type {@code invalid-input} from {@link ProblemResponse};
 * the browser's form-problems extension shows each violation on its field, and nothing is swapped. A table nobody sits
 * at breaks a Business rule, a 409 {@code table-not-occupied}; an unknown table is a 404.
 */
@RunOnVirtualThread
@Path("/tables/{number}/orders")
public class OrderActionReceiver {

	private static final Logger LOG = Logger.getLogger(OrderActionReceiver.class);

	@Inject
	OrderHandler orderHandler;

	@Inject
	UiEventsSSE uiEventsSSE;

	@POST
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	// No @Produces: the browser's Accept (htmx sends text/html) reaches this method unchanged through the Front
	// server, and the answer is a 204 or problem details whose media type ProblemResponse sets itself.
	public Response place(@PathParam("number") int number, @FormParam("item") String item, @FormParam("quantity") String quantity) {
		LOG.infof("ORDER_FORM_RECEIVED table=%d item=%s quantity=%s", number, item, quantity);
		return switch (Order.parse(item, quantity)) {
			case Order order -> {
				PlacedOrder placed = orderHandler.place(number, order);
				// The header reaches the page that asked, the push every other open page.
				uiEventsSSE.broadcast(UiEventName.OrderPlaced.name(), String.valueOf(placed.id()));
				yield Response.noContent()
					.header(HtmxHeaders.HX_TRIGGER, UiEventName.OrderPlaced.name())
					.build();
			}
			case ParsedOrder.Invalid invalid ->
				ProblemResponse.invalidInput(LOG, "ORDER_FORM_INVALID", FieldViolation.of(invalid.violations()));
		};
	}

	@ServerExceptionMapper
	public Response mapTableNotOccupied(TableNotOccupied e) {
		return ProblemResponse.of(LOG, "TABLE_NOT_OCCUPIED", ActionProblem.TABLE_NOT_OCCUPIED, Map.of("table", e.number()));
	}

	@ServerExceptionMapper
	public Response mapUnknownTable(UnknownTable e) {
		LOG.infof("TABLE_UNKNOWN table=%d", e.number());
		return ProblemResponse.aboutBlank(Response.Status.NOT_FOUND);
	}
}
