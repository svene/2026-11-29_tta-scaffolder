package org.acme.shop.feature.delivery;

import org.apache.avro.Schema;
import org.apache.avro.SchemaCompatibility;
import org.apache.avro.SchemaCompatibility.SchemaCompatibilityType;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The offline compatibility check of this app's own schema, no registry needed: the same check the registry's
 * BACKWARD rule makes at deployment, run in the build. The last released version is committed under
 * src/test/resources/avro-history; the current schema (the generated class's) must read what it wrote, so a consumer
 * that upgrades to the current schema still reads the records already on the topic. When releasing a new version,
 * add it as DeliveryConfirmation-v&lt;n&gt;.avsc and point the test at it.
 */
class DeliveryConfirmationCompatibilityTest {

    static final Schema CURRENT = DeliveryConfirmation.getClassSchema();
    static final String LAST_RELEASED = "DeliveryConfirmation-v1.avsc";

    @Test
    void current_schema_reads_what_v1_wrote() throws IOException {
        assertThat(compatibility(CURRENT, history(LAST_RELEASED)))
            .isEqualTo(SchemaCompatibilityType.COMPATIBLE);
    }

    /** The check bites: a new field without a default can't be filled from v1 data. */
    @Test
    void a_new_field_without_default_is_incompatible() throws IOException {
        var fields = new ArrayList<Schema.Field>();
        CURRENT.getFields().forEach(field -> fields.add(new Schema.Field(field, field.schema())));
        fields.add(new Schema.Field("warehouse", Schema.create(Schema.Type.STRING)));
        Schema broken = Schema.createRecord(CURRENT.getName(), null, CURRENT.getNamespace(), false, fields);

        assertThat(compatibility(broken, history(LAST_RELEASED)))
            .isEqualTo(SchemaCompatibilityType.INCOMPATIBLE);
    }

    private static SchemaCompatibilityType compatibility(Schema reader, Schema writer) {
        return SchemaCompatibility.checkReaderWriterCompatibility(reader, writer).getType();
    }

    private static Schema history(String file) throws IOException {
        try (InputStream in = DeliveryConfirmationCompatibilityTest.class.getResourceAsStream("/avro-history/" + file)) {
            return new Schema.Parser().parse(in);
        }
    }
}
