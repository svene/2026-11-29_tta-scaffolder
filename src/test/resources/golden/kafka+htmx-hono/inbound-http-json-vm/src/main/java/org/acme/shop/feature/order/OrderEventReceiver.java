package org.acme.shop.feature.order;

import org.acme.shop.cross.htmlrender.app.UiEventName;
import org.acme.shop.cross.htmlrender.infra.UiEventsSSE;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

/**
 * Receives OrderHandler's OrderReceived event (an order came back from Kafka) and tells every open browser over
 * server-sent events, so the OrderList re-fetches itself without the user doing anything.
 */
@ApplicationScoped
public class OrderEventReceiver {

	@Inject
	UiEventsSSE uiEventsSSE;

	void on(@Observes OrderReceived event) {
		uiEventsSSE.broadcast(UiEventName.OrderReceived.name());
	}
}
