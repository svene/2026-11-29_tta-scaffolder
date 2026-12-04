package org.acme.shop.feature.reservation;

import io.quarkus.kafka.client.serialization.ObjectMapperDeserializer;

public class ReservationMessageDeserializer extends ObjectMapperDeserializer<ReservationMessage> {

    public ReservationMessageDeserializer() {
        super(ReservationMessage.class);
    }
}
