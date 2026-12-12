package org.acme.shop.feature.delivery;

import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A sample use case fed by an external system: a supplier announces a delivery on the Avro topic "deliveries", and
 * DeliveryNotificationReceiver in inbound-kafka turns it into a {@link Delivery} and calls {@link #receive}. Its public
 * methods are its inbound port. Replace it with your own feature slice.
 */
@ApplicationScoped
public class DeliveryHandler {

    private static final Logger LOG = Logger.getLogger(DeliveryHandler.class);

    private final List<Delivery> received = new CopyOnWriteArrayList<>();

    public void receive(Delivery delivery) {
        LOG.infof("DELIVERY_PROCESSING productName=%s quantity=%d", delivery.productName(), delivery.quantity());
        received.add(delivery);
    }

    /** Every delivery received, oldest first. */
    public List<Delivery> received() {
        return List.copyOf(received);
    }
}
