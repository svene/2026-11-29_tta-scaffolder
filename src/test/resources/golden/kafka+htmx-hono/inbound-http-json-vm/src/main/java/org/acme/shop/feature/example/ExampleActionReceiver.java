package org.acme.shop.feature.example;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.app.UiRouteName;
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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The example slice's mutations, for the htmx UI: the same use case as ExampleReceiver (JSON, for other clients),
 * here fed by a form. A success is 204 plus an HX-Trigger event the affected components re-fetch on; invalid input is
 * a 400 whose {route, vm} envelope re-renders the form with the submitted values and their errors.
 */
@Path("/example")
public class ExampleActionReceiver {

	private static final Logger LOG = Logger.getLogger(ExampleActionReceiver.class);

	@Inject
	ExampleHandler exampleHandler;

	@POST
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	@Produces(MediaType.APPLICATION_JSON)
	public Response accept(@FormParam("name") String name, @FormParam("count") String count) {
		LOG.infof("EXAMPLE_FORM_RECEIVED name=%s count=%s", name, count);
		Map<String, String> errors = validate(name, count);
		if (!errors.isEmpty()) {
			LOG.warnf("EXAMPLE_FORM_INVALID %s", errors);
			var form = new ExampleFormVM(name == null ? "" : name, count == null ? "" : count, errors);
			return Response.status(Response.Status.BAD_REQUEST)
				.entity(new UiResponse(UiRouteName.ExampleForm, form))
				.build();
		}
		exampleHandler.accept(new Example(name, Integer.parseInt(count.strip())));
		return Response.noContent()
			.header(HtmxHeaders.HX_TRIGGER, UiEventName.ExampleAccepted.name())
			.build();
	}

	/**
	 * A demo check on plain Strings, the same rules as ExampleReceiver.validate; empty means valid. The validation
	 * Technique replaces it with Example.parse(); a real feature's form parses its input into a domain value the same way.
	 */
	static Map<String, String> validate(String name, String count) {
		Map<String, String> errors = new LinkedHashMap<>();
		String text = count == null ? "" : count.strip();
		if (text.isEmpty()) {
			errors.put("count", "must not be blank");
		} else if (!text.matches("[+-]?\\d{1,9}")) {
			errors.put("count", "must be a number");
		} else if (Integer.parseInt(text) <= 0) {
			errors.put("count", "must be greater than 0");
		}
		if (name == null || name.isBlank()) {
			errors.put("name", "must not be blank");
		}
		return errors;
	}
}
