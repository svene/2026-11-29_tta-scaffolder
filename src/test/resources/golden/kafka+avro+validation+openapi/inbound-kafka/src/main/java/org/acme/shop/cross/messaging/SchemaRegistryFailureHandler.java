package org.acme.shop.cross.messaging;

import com.microsoft.kiota.ApiException;
import io.smallrye.common.annotation.Identifier;
import io.smallrye.mutiny.Uni;
import io.smallrye.reactive.messaging.kafka.DeserializationFailureHandler;
import jakarta.enterprise.context.ApplicationScoped;
import org.apache.kafka.common.header.Headers;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.time.Duration;

/**
 * Handles what Apicurio's Avro deserializer cannot read, for every channel that names it in
 * {@code value-deserialization-failure-handler}. Three cases:
 * <ul>
 *   <li>the registry is unreachable (I/O error or 5xx): not the message's fault. Retried; if the registry stays down,
 *       the failure is thrown and the channel stops without committing, so the message is read again later</li>
 *   <li>the message has no schema id (it does not start with the magic byte 0 and a 4-byte id, e.g. plain JSON):
 *       dead-lettered with the reason "no schema id"</li>
 *   <li>the registry does not know the id (404): dead-lettered with the reason "unknown schema id N"</li>
 * </ul>
 * Any other failure is dead-lettered with its own message. The reason becomes the record's
 * {@code dead-letter-reason} header, the original failure its {@code dead-letter-cause}.
 */
@ApplicationScoped
@Identifier(SchemaRegistryFailureHandler.IDENTIFIER)
public class SchemaRegistryFailureHandler implements DeserializationFailureHandler<Object> {

    public static final String IDENTIFIER = "schema-registry-failure-handler";

    private static final byte MAGIC_BYTE = 0;
    private static final int SCHEMA_ID_LENGTH = 4;

    @ConfigProperty(name = "schema-registry-failure-handler.retries", defaultValue = "3")
    int retries;

    @ConfigProperty(name = "schema-registry-failure-handler.backoff", defaultValue = "500ms")
    Duration backoff;

    @Override
    public Object decorateDeserialization(Uni<Object> deserialization, String topic, boolean isKey,
                                          String deserializer, byte[] data, Headers headers) {
        return deserialization
            .onFailure(SchemaRegistryFailureHandler::isRegistryUnavailable).retry().withBackOff(backoff).atMost(retries)
            .onFailure(failure -> !isRegistryUnavailable(failure)).recoverWithItem(failure -> {
                DeserializationFailureHandler.addFailureDetailsToHeaders(deserializer, topic, isKey, headers, data,
                    new UndecodableMessageException(reason(data, failure), failure));
                return null;
            })
            .await().indefinitely();
    }

    static String reason(byte[] data, Throwable failure) {
        if (data == null || data.length < 1 + SCHEMA_ID_LENGTH || data[0] != MAGIC_BYTE) {
            return "no schema id";
        }
        if (hasStatus(failure, 404)) {
            return "unknown schema id " + ByteBuffer.wrap(data, 1, SCHEMA_ID_LENGTH).getInt();
        }
        return String.valueOf(failure.getMessage());
    }

    static boolean isRegistryUnavailable(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause()) {
            if (t instanceof IOException || t instanceof ApiException api && api.getResponseStatusCode() >= 500) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasStatus(Throwable failure, int status) {
        for (Throwable t = failure; t != null; t = t.getCause()) {
            if (t instanceof ApiException api && api.getResponseStatusCode() == status) {
                return true;
            }
        }
        return false;
    }

    /** A message this channel cannot decode; its message is the dead-letter reason. */
    static final class UndecodableMessageException extends RuntimeException {
        UndecodableMessageException(String reason, Throwable cause) {
            super(reason, cause);
        }
    }
}
