package org.acme.shop.feature.reservation;

import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;

import java.time.temporal.ChronoUnit;

/**
 * Inbound adapter of the reservation slice for topic "reservation" (channel "reservation-in"): maps each message to an
 * {@link Reservation} and hands it to {@link ReservationHandler#accept}. Undeserializable messages never arrive here;
 * SmallRye sends them to the dead-letter topic "reservation-dlq". A failing call is retried, then dead-lettered.
 */
@ApplicationScoped
public class ReservationMessageReceiver {

    private static final Logger LOG = Logger.getLogger(ReservationMessageReceiver.class);

    @Inject
    ReservationHandler reservationHandler;

    @Incoming("reservation-in")
    @Blocking
    @Retry(maxRetries = 3, delay = 1, delayUnit = ChronoUnit.SECONDS)
    public void receive(ReservationMessage message) {
        LOG.infof("RESERVATION_RECEIVED %s", message);
        if (message == null) {
            return; // tombstone or undeserializable payload
        }
        reservationHandler.accept(new Reservation(message.name(), message.persons()));
    }
}
