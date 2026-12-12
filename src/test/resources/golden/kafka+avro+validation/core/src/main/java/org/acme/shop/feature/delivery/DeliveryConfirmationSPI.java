package org.acme.shop.feature.delivery;

/**
 * The delivery slice's outbound port: tells the supplier that a delivery was received. Implemented outside core, by
 * DeliveryConfirmationPublishService in outbound-kafka, which publishes it to the Avro topic "delivery-confirmations".
 */
public interface DeliveryConfirmationSPI {

    void confirm(Delivery delivery);
}
