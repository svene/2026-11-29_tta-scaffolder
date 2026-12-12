package org.acme.shop.feature.delivery;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A sample use case that talks to an external system both ways: a supplier announces a delivery on the Avro topic
 * "deliveries", and DeliveryNotificationReceiver in inbound-kafka turns it into a {@link Delivery} and calls
 * {@link #receive}; the handler confirms it to the supplier through {@link DeliveryConfirmationSPI} (the Avro topic
 * "delivery-confirmations", whose schema this app owns). Its public methods are its inbound port. Replace it with your
 * own feature slice.
 */
@ApplicationScoped
public class DeliveryHandler {

    private static final Logger LOG = Logger.getLogger(DeliveryHandler.class);

    private final List<Delivery> received = new CopyOnWriteArrayList<>();

    @Inject
    DeliveryConfirmationSPI deliveryConfirmationSPI;

    /** Stores the delivery and confirms it to the supplier. */
    public void receive(Delivery delivery) {
        LOG.infof("DELIVERY_PROCESSING productName=%s quantity=%d", delivery.productName(), delivery.quantity());
        received.add(delivery);
        deliveryConfirmationSPI.confirm(delivery);
    }

    /** Every delivery received, oldest first. */
    public List<Delivery> received() {
        return List.copyOf(received);
    }
}
