package org.acme.shop.external.supplier;

import io.quarkus.arc.profile.UnlessBuildProfile;
import io.smallrye.reactive.messaging.kafka.Record;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.concurrent.CompletionStage;

/**
 * External surrogate of a supplier: announces deliveries on the Avro topic "deliveries", as the real supplier would.
 * For development and tests only; off in production, where the real supplier sends.
 * <p>
 * Sends a {@link GenericRecord} built from its own copy of the schema (avro/DeliveryNotification.avsc, version 1),
 * not the class inbound-kafka generates: the surrogate shares no type with the adapter it talks to, and a second
 * generated class of the same name in the same JVM would clash. Apicurio's serializer registers the schema with the
 * registry and puts its id in front of the payload. The key is a string, the product name.
 */
@ApplicationScoped
@UnlessBuildProfile("prod")
public class SupplierDeliveries {

    static final Schema SCHEMA = load("/avro/DeliveryNotification.avsc");

    @Inject
    @Channel("supplier-deliveries-out")
    Emitter<Record<String, GenericRecord>> emitter;

    public CompletionStage<Void> announce(String productName, int quantity) {
        GenericRecord notification = new GenericData.Record(SCHEMA);
        notification.put("productName", productName);
        notification.put("quantity", quantity);
        return emitter.send(Record.of(productName, notification));
    }

    private static Schema load(String resource) {
        try (InputStream in = SupplierDeliveries.class.getResourceAsStream(resource)) {
            return new Schema.Parser().parse(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
