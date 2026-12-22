package org.acme.shop.feature.delivery;

import io.smallrye.reactive.messaging.kafka.api.OutgoingKafkaRecordMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.eclipse.microprofile.reactive.messaging.Metadata;
import org.jboss.logging.Logger;

import java.util.concurrent.CompletableFuture;

/**
 * Outbound adapter of the delivery slice: implements {@link DeliveryConfirmationSPI} by publishing to the Avro topic
 * "delivery-confirmations" (channel "delivery-confirmations-out", configured in application.properties), keyed by the
 * product name. This app owns the schema: src/main/avro/DeliveryConfirmation.avsc, from which quarkus-avro generates
 * the Wire type {@link DeliveryConfirmation}. It stays in this module; here the domain value becomes the wire value.
 * Sending is asynchronous: a failed send is only logged.
 */
@ApplicationScoped
public class DeliveryConfirmationPublishService implements DeliveryConfirmationSPI {

    private static final Logger LOG = Logger.getLogger(DeliveryConfirmationPublishService.class);

    @Inject
    @Channel("delivery-confirmations-out")
    Emitter<DeliveryConfirmation> emitter;

    @Override
    public void confirm(Delivery delivery) {
        // The builder, not the all-args constructor: a field added with a default keeps this code compiling.
        DeliveryConfirmation confirmation = DeliveryConfirmation.newBuilder()
            .setProductName(delivery.productName())
            .setQuantity(delivery.quantity())
            .build();
        LOG.infof("DELIVERY_CONFIRMING %s", confirmation);
        emitter.send(Message.of(confirmation)
            .withMetadata(Metadata.of(OutgoingKafkaRecordMetadata.<String>builder().withKey(delivery.productName()).build()))
            .withNack(failure -> {
                LOG.errorf(failure, "DELIVERY_CONFIRM_FAILED %s", confirmation);
                return CompletableFuture.completedFuture(null);
            }));
    }
}
