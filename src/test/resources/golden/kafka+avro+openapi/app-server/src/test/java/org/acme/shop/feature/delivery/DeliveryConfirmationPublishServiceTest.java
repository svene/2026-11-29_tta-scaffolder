package org.acme.shop.feature.delivery;

import io.apicurio.registry.serde.avro.AvroKafkaDeserializer;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reads topic "delivery-confirmations" as the supplier would: a plain {@code KafkaConsumer} with Apicurio's
 * deserializer and the Dev Services registry (needs Docker), so the record must carry a schema id the registry knows,
 * and decodes without this application's generated class.
 */
@QuarkusTest
class DeliveryConfirmationPublishServiceTest {

    static final String TOPIC = "delivery-confirmations";

    @Inject
    DeliveryHandler deliveryHandler;

    @Test
    void a_received_delivery_is_confirmed_as_avro() {
        deliveryHandler.receive(new Delivery("confirm-bread", 2));

        var confirmations = readConfirmations("confirm-bread");
        GenericRecord confirmation = confirmations.getFirst().value();
        assertThat(confirmation.getSchema().getFullName()).isEqualTo("org.acme.shop.feature.delivery.DeliveryConfirmation");
        assertThat(confirmation.get("productName")).hasToString("confirm-bread");
        assertThat(confirmation.get("quantity")).isEqualTo(2);
        assertThat(confirmation.get("remark")).isNull();
    }

    private static List<ConsumerRecord<String, GenericRecord>> readConfirmations(String key) {
        Config config = ConfigProvider.getConfig();
        try (var consumer = new KafkaConsumer<String, GenericRecord>(Map.of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, config.getValue("kafka.bootstrap.servers", String.class),
            ConsumerConfig.GROUP_ID_CONFIG, "supplier-" + UUID.randomUUID(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, AvroKafkaDeserializer.class,
            "apicurio.registry.url", config.getValue("mp.messaging.connector.smallrye-kafka.apicurio.registry.url", String.class)))) {
            consumer.subscribe(List.of(TOPIC));
            var records = new ArrayList<ConsumerRecord<String, GenericRecord>>();
            long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
            while (System.nanoTime() < deadline && records.isEmpty()) {
                consumer.poll(Duration.ofMillis(500)).forEach(record -> {
                    if (key.equals(record.key())) {
                        records.add(record);
                    }
                });
            }
            assertThat(records).as("a confirmation with key %s on %s", key, TOPIC).isNotEmpty();
            return records;
        }
    }
}
