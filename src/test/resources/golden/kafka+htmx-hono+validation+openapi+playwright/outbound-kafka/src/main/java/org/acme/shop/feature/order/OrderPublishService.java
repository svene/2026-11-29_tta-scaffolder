package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.jboss.logging.Logger;

/**
 * Outbound adapter of the order slice: implements {@link OrderSPI} by publishing to topic "orders" (channel
 * "orders-out", configured in application.properties). Sending is asynchronous: {@link #publish} returns once the
 * message is handed to the Kafka client, and a failed send is only logged.
 */
@ApplicationScoped
public class OrderPublishService implements OrderSPI {

    private static final Logger LOG = Logger.getLogger(OrderPublishService.class);

    /**
     * The wire shape on topic "orders": the same JSON as OrderMessage in inbound-kafka. Its own type, since modules
     * do not depend on each other; nested, so the two never clash on the classpath.
     */
    @RegisterForReflection
    public record OrderMessage(long id, int table, String item, int quantity) {
    }

    @Inject
    @Channel("orders-out")
    Emitter<OrderMessage> emitter;

    @Override
    public void publish(PlacedOrder order) {
        var message = new OrderMessage(order.id(), order.table(), order.item(), order.quantity());
        LOG.infof("ORDER_PUBLISHING %s", message);
        emitter.send(message).whenComplete((ok, failure) -> {
            if (failure != null) {
                LOG.errorf(failure, "ORDER_PUBLISH_FAILED %s", message);
            }
        });
    }
}
