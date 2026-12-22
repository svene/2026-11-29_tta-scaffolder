package org.acme.shop.feature.delivery;

import org.apache.avro.Schema;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Writes the schema to register at deployment: target/registry/delivery-confirmations-value.avsc, the schema of the
 * generated class exactly as the serializer sends it ({@code getClassSchema().toString()}). Not
 * src/main/avro/DeliveryConfirmation.avsc: quarkus-avro adds {@code "avro.java.string":"String"} to the generated
 * schema, and the serializer finds its version in the registry by content, so only this text matches. The deployment
 * registers this file under subject delivery-confirmations-value; see "Avro channel" in docs/kafka-messaging.md.
 */
class DeliveryConfirmationRegistryFileTest {

    static final Path REGISTRY_FILE = Path.of("target/registry/delivery-confirmations-value.avsc");

    @Test
    void writes_the_schema_the_serializer_sends() throws IOException {
        String schema = DeliveryConfirmation.getClassSchema().toString();
        Files.createDirectories(REGISTRY_FILE.getParent());
        Files.writeString(REGISTRY_FILE, schema);

        assertThat(new Schema.Parser().parse(Files.readString(REGISTRY_FILE)))
            .isEqualTo(DeliveryConfirmation.getClassSchema());
    }
}
