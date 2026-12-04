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

import java.util.Map;

/**
 * The example slice's mutations. A success is 204 plus an HX-Trigger event the affected components re-fetch on;
 * invalid input is a 400 whose {route, vm} envelope re-renders the form with its errors.
 */
@Path("/example")
public class ExampleActionReceiver {

	private static final Logger LOG = Logger.getLogger(ExampleActionReceiver.class);

	@Inject
	ExampleGuestbookHandler guestbook;

	@POST
	@Path("/guests")
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	@Produces(MediaType.APPLICATION_JSON)
	public Response sign(@FormParam("name") String name) {
		LOG.infof("EXAMPLE_GUEST_RECEIVED name=%s", name);
		Map<String, String> errors = validate(name);
		if (!errors.isEmpty()) {
			LOG.warnf("EXAMPLE_GUEST_INVALID %s", errors);
			var form = new ExampleSignFormVM(name == null ? "" : name, errors);
			return Response.status(Response.Status.BAD_REQUEST)
				.entity(new UiResponse(UiRouteName.ExampleSignForm, form))
				.build();
		}
		guestbook.sign(new ExampleGuest(name));
		return Response.noContent()
			.header(HtmxHeaders.HX_TRIGGER, UiEventName.ExampleGuestSigned.name())
			.build();
	}

	/**
	 * A demo check on a plain String; empty means valid. The validation Technique replaces it with ExampleGuest.parse();
	 * a real feature's form parses its input into a domain value the same way.
	 */
	static Map<String, String> validate(String name) {
		if (name == null || name.isBlank()) {
			return Map.of("name", "must not be blank");
		}
		return Map.of();
	}
}
