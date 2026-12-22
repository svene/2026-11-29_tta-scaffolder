package org.acme.shop.external.supplier;

import io.quarkus.arc.profile.IfBuildProfile;
import io.smallrye.reactive.messaging.kafka.Record;
import jakarta.inject.Inject;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletionStage;

/**
 * Dev mode only: lets a developer make the supplier send a delivery, see "Sending a delivery in dev mode" in the
 * README.
 * <ul>
 *   <li>{@code POST /dev/send-deliveries?productName=bread&quantity=3}: a valid message, through
 *       {@link SupplierDeliveries} and the real Avro serializer</li>
 *   <li>{@code POST /dev/send-deliveries?broken=true}: the same values as plain JSON, without a schema id, to try the
 *       dead-letter topic "deliveries-dlq" (reason "no schema id")</li>
 * </ul>
 */
@IfBuildProfile("dev")
@Path("/dev/send-deliveries")
public class SupplierDevResource {

    @Inject
    SupplierDeliveries supplier;

    @Inject
    @Channel("supplier-deliveries-broken-out")
    Emitter<Record<String, byte[]>> broken;

    @POST
    @Produces(MediaType.TEXT_PLAIN)
    public CompletionStage<String> send(@QueryParam("productName") @DefaultValue("bread") String productName,
                                        @QueryParam("quantity") @DefaultValue("1") int quantity,
                                        @QueryParam("broken") boolean withoutSchemaId) {
        if (withoutSchemaId) {
            String json = "{\"productName\": \"" + productName + "\", \"quantity\": " + quantity + "}";
            return broken.send(Record.of(productName, json.getBytes(StandardCharsets.UTF_8)))
                .thenApply(sent -> "sent without schema id: " + json + "\n");
        }
        return supplier.announce(productName, quantity)
            .thenApply(sent -> "sent: productName=" + productName + " quantity=" + quantity + "\n");
    }
}
