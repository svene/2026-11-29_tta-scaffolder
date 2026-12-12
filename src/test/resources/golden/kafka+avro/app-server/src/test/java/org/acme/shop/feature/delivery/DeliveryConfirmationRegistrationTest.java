package org.acme.shop.feature.delivery;

import io.apicurio.registry.serde.avro.AvroKafkaDeserializer;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Registration at deployment, played against the Dev Services registry (needs Docker) with auto-register off, as in
 * production: the test registers outbound-kafka's target/registry/delivery-confirmations-value.avsc (written by
 * DeliveryConfirmationRegistryFileTest) with the rule BACKWARD, then a newer version, as the next release's deployment
 * would. This application, still on the older class, keeps sending: the serializer finds its own version by content.
 * That is the rolling deployment. It sends on its own topic, so no auto-registered schema of another test interferes.
 */
@QuarkusTest
@TestProfile(DeliveryConfirmationRegistrationTest.RegisteredAtDeployment.class)
class DeliveryConfirmationRegistrationTest {

    static final String TOPIC = "delivery-confirmations-registered";
    static final String SUBJECT = TOPIC + "-value";
    static final Path REGISTRY_FILE = Path.of("../outbound-kafka/target/registry/delivery-confirmations-value.avsc");

    public static class RegisteredAtDeployment implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(
                "%test.mp.messaging.outgoing.delivery-confirmations-out.apicurio.registry.auto-register", "false",
                "mp.messaging.outgoing.delivery-confirmations-out.topic", TOPIC);
        }
    }

    @Inject
    DeliveryConfirmationSPI deliveryConfirmationSPI;

    @Test
    void the_older_version_keeps_sending_after_a_newer_one_is_registered() throws Exception {
        assertThat(REGISTRY_FILE).as("written by outbound-kafka's DeliveryConfirmationRegistryFileTest").exists();
        String registered = Files.readString(REGISTRY_FILE);
        post("/groups/default/artifacts", """
            {"artifactId":"%s","artifactType":"AVRO","firstVersion":{"content":{"content":%s,"contentType":"application/json"}}}"""
            .formatted(SUBJECT, json(registered)));
        post("/groups/default/artifacts/" + SUBJECT + "/rules", """
            {"ruleType":"COMPATIBILITY","config":"BACKWARD"}""");
        post("/groups/default/artifacts/" + SUBJECT + "/versions", """
            {"content":{"content":%s,"contentType":"application/json"}}""".formatted(json(withWarehouse(registered))));

        deliveryConfirmationSPI.confirm(new Delivery("registered-bread", 4));

        GenericRecord confirmation = readConfirmation("registered-bread").value();
        assertThat(confirmation.getSchema().getField("warehouse")).as("written with this application's version").isNull();
        assertThat(confirmation.get("productName")).hasToString("registered-bread");
        assertThat(confirmation.get("quantity")).isEqualTo(4);
    }

    /** The next release's schema: an added optional field, BACKWARD compatible. */
    private static String withWarehouse(String schemaText) {
        Schema schema = new Schema.Parser().parse(schemaText);
        var fields = new ArrayList<Schema.Field>();
        schema.getFields().forEach(field -> fields.add(new Schema.Field(field, field.schema())));
        Schema optionalString = Schema.createUnion(Schema.create(Schema.Type.NULL), Schema.create(Schema.Type.STRING));
        fields.add(new Schema.Field("warehouse", optionalString, null, Schema.Field.NULL_DEFAULT_VALUE));
        return Schema.createRecord(schema.getName(), schema.getDoc(), schema.getNamespace(), false, fields).toString();
    }

    private static void post(String path, String body) throws IOException, InterruptedException {
        HttpResponse<String> response = HttpClient.newHttpClient().send(
            HttpRequest.newBuilder(URI.create(registryUrl() + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("POST %s: %s", path, response.body()).isBetween(200, 299);
    }

    private static String json(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    private static String registryUrl() {
        return ConfigProvider.getConfig().getValue("mp.messaging.connector.smallrye-kafka.apicurio.registry.url", String.class);
    }

    private static ConsumerRecord<String, GenericRecord> readConfirmation(String key) {
        Config config = ConfigProvider.getConfig();
        try (var consumer = new KafkaConsumer<String, GenericRecord>(Map.of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, config.getValue("kafka.bootstrap.servers", String.class),
            ConsumerConfig.GROUP_ID_CONFIG, "supplier-" + UUID.randomUUID(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, AvroKafkaDeserializer.class,
            "apicurio.registry.url", registryUrl()))) {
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
            return records.getFirst();
        }
    }
}
