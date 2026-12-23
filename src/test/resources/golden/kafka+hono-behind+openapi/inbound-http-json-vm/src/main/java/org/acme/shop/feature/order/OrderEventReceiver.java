package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.UiEventsSSE;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

/**
 * Receives OrderHandler's OrderReceived event (an order came back from Kafka) and tells every open browser over
 * server-sent events, so the kitchen and the table order lists re-fetch themselves without the user doing anything.
 */
@ApplicationScoped
public class OrderEventReceiver {

	private static final Logger LOG = Logger.getLogger(OrderEventReceiver.class);

	@Inject
	UiEventsSSE uiEventsSSE;

	void on(@Observes OrderReceived event) {
		LOG.infof("ORDER_RECEIVED_EVENT id=%d", event.id());
		uiEventsSSE.broadcast(UiEventName.OrderReceived.name(), String.valueOf(event.id()));
	}
}
