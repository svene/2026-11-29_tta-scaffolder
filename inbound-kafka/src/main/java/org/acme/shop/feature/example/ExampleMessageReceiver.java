package org.acme.shop.feature.example;

import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;

import java.time.temporal.ChronoUnit;

/**
 * Inbound adapter of the example slice for topic "example" (channel "example-in"): maps each message to an
 * {@link Example} and hands it to {@link ExampleHandler#accept}. Undeserializable messages never arrive here;
 * SmallRye sends them to the dead-letter topic "example-dlq". A failing call is retried, then dead-lettered.
 */
@ApplicationScoped
public class ExampleMessageReceiver {

    private static final Logger LOG = Logger.getLogger(ExampleMessageReceiver.class);

    @Inject
    ExampleHandler exampleHandler;

    @Incoming("example-in")
    @Blocking
    @Retry(maxRetries = 3, delay = 1, delayUnit = ChronoUnit.SECONDS)
    public void receive(ExampleMessage message) {
        LOG.infof("EXAMPLE_RECEIVED %s", message);
        if (message == null) {
            return; // tombstone or undeserializable payload
        }
        exampleHandler.accept(new Example(message.name(), message.count()));
    }
}
