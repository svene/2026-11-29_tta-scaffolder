package org.acme.shop.feature.example;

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
 * The example slice's mutations, for the htmx UI: the same use case as ExampleReceiver (JSON, for other clients),
 * here fed by a form. The form's text becomes an {@link Example} only through {@link Example#parse(String, String)}.
 * A success is 204 plus an HX-Trigger event the affected components re-fetch on; invalid input is a 400 whose
 * {route, vm} envelope re-renders the form with the submitted values and their errors.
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
		return switch (Example.parse(name, count)) {
			case Example example -> {
				exampleHandler.accept(example);
				yield Response.noContent()
					.header(HtmxHeaders.HX_TRIGGER, UiEventName.ExampleAccepted.name())
					.build();
			}
			case ParsedExample.Invalid invalid -> {
				Map<String, String> errors = FormErrors.of(invalid.violations());
				LOG.warnf("EXAMPLE_FORM_INVALID %s", errors);
				var form = new ExampleFormVM(name == null ? "" : name, count == null ? "" : count, errors);
				yield Response.status(Response.Status.BAD_REQUEST)
					.entity(new UiResponse(UiRouteName.ExampleForm, form))
					.build();
			}
		};
	}
}
