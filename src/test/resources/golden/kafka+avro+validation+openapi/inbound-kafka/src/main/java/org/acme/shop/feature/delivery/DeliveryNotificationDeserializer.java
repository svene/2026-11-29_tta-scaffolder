package org.acme.shop.feature.delivery;

import io.apicurio.registry.serde.avro.AvroDatumProvider;
import io.apicurio.registry.serde.avro.AvroDeserializer;
import io.apicurio.registry.serde.avro.AvroKafkaDeserializer;
import org.apache.avro.Schema;
import org.apache.avro.io.DatumReader;
import org.apache.avro.io.DatumWriter;
import org.apache.avro.specific.SpecificData;
import org.apache.avro.specific.SpecificDatumReader;

import java.util.Map;

/**
 * Apicurio's deserializer with the reader schema pinned to the generated class {@link DeliveryNotification}. The
 * writer schema comes from the registry (the schema id in front of the message); Avro resolves it to this module's
 * copy, so a field the supplier adds later is dropped and one it leaves out gets its default.
 * <p>
 * Replaces {@code apicurio.registry.use-specific-avro-reader=true}, which looks the class up by the writer schema's
 * full name through a class loader that, under Quarkus, does not see it: every valid message went to the dead-letter
 * topic ("Error getting schema [...]").
 */
public class DeliveryNotificationDeserializer extends AvroKafkaDeserializer<DeliveryNotification> {

    private static final SpecificData SPECIFIC_DATA = new SpecificData(DeliveryNotification.class.getClassLoader());

    @Override
    public void configure(Map<String, ?> configs, boolean isKey) {
        super.configure(configs, isKey);
        ((AvroDeserializer<DeliveryNotification>) delegatedDeserializer).setAvroDatumProvider(new ReaderSchemaProvider());
    }

    private static final class ReaderSchemaProvider implements AvroDatumProvider<DeliveryNotification> {

        @Override
        public DatumReader<DeliveryNotification> createDatumReader(Schema writerSchema) {
            return new SpecificDatumReader<>(writerSchema, DeliveryNotification.getClassSchema(), SPECIFIC_DATA);
        }

        @Override
        public DatumWriter<DeliveryNotification> createDatumWriter(DeliveryNotification data, Schema schema) {
            throw new UnsupportedOperationException("deserializer only");
        }

        @Override
        public Schema toSchema(DeliveryNotification data) {
            return data.getSchema();
        }
    }
}
