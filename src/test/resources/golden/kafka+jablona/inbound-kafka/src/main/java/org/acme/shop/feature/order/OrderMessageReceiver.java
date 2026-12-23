package org.acme.shop.feature.order;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;

import java.time.temporal.ChronoUnit;

/**
 * Inbound adapter of the order slice for topic "orders" (channel "orders-in"): the kitchen's side. Each message
 * names a placed order by id; {@link OrderHandler#receive} moves it to the kitchen. Undeserializable messages never arrive here;
 * SmallRye sends them to the dead-letter topic "orders-dlq". A failing call is retried, then dead-lettered.
 */
@ApplicationScoped
public class OrderMessageReceiver {

    private static final Logger LOG = Logger.getLogger(OrderMessageReceiver.class);

    @Inject
    OrderHandler orderHandler;

    @Incoming("orders-in")
    @RunOnVirtualThread
    @Retry(maxRetries = 3, delay = 1, delayUnit = ChronoUnit.SECONDS)
    public void receive(OrderMessage message) {
        LOG.infof("ORDER_RECEIVED %s", message);
        if (message == null) {
            return; // tombstone or undeserializable payload
        }
        orderHandler.receive(message.id());
    }
}
