package org.acme.shop.feature.reservation;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

/**
 * Drives the reservation consumer through a real broker (Dev Services, needs Docker). A plain Kafka producer with raw
 * String serdes, so the test sends exactly the bytes a foreign producer would, and needs no channel config.
 */
@QuarkusTest
class ReservationMessageReceiverTest {

    static final String TOPIC = "reservation";

    static KafkaProducer<String, String> producer;
    static String bootstrap;

    @Inject
    ReservationHandler reservationHandler;

    @BeforeAll
    static void createProducer() {
        bootstrap = ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class);
        producer = new KafkaProducer<>(Map.of(
            ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
            ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
            ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
    }

    @AfterAll
    static void closeProducer() {
        producer.close();
    }

    @Test
    void valid_message_reaches_the_handler() throws Exception {
        send("{\"name\": \"kafka-guest\", \"persons\": 3}");

        awaitAccepted("kafka-guest");
        assertThat(reservationHandler.accepted()).extracting(Reservation::name, Reservation::persons).contains(tuple("kafka-guest", 3));
    }

    private static void send(String value) throws Exception {
        producer.send(new ProducerRecord<>(TOPIC, value)).get();
    }

    private void awaitAccepted(String name) {
        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(reservationHandler.accepted()).extracting(Reservation::name).contains(name));
    }
}
