package org.acme.shop.feature.example;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.junit.jupiter.api.Test;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Sends a JSON message to topic "example" through a real broker (Dev Services, needs Docker). */
@QuarkusTest
class ExampleMessageReceiverTest {

    @Inject
    @Channel("example-test-out")
    Emitter<String> emitter;

    @Inject
    ExampleHandler exampleHandler;

    @Test
    void message_reaches_the_handler() {
        emitter.send("{\"name\": \"kafka-widget\", \"count\": 3}");

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(exampleHandler.accepted()).contains(new Example("kafka-widget", 3)));
    }
}
