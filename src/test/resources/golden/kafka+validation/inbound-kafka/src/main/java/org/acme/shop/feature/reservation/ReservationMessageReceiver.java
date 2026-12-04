package org.acme.shop.feature.reservation;

import org.acme.shop.cross.messaging.UnprocessableMessageException;
import org.acme.shop.cross.validation.FieldViolation;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;

import java.time.temporal.ChronoUnit;

/**
 * Inbound adapter of the reservation slice for topic "reservation" (channel "reservation-in"). Three outcomes:
 * <ul>
 *   <li>valid: {@link ReservationHandler#accept}</li>
 *   <li>well-formed but invalid ({@link ParsedReservation.Invalid}): logged as RESERVATION_INVALID and skipped; a retry
 *       or the dead-letter topic would not make it valid</li>
 *   <li>unprocessable (tombstone here; undeserializable messages never arrive, SmallRye sends them to the
 *       dead-letter topic itself): {@link UnprocessableMessageException}, which skips the retries and goes to
 *       the dead-letter topic "reservation-dlq"</li>
 * </ul>
 * Any other exception is treated as transient: retried, then dead-lettered.
 */
@ApplicationScoped
public class ReservationMessageReceiver {

    private static final Logger LOG = Logger.getLogger(ReservationMessageReceiver.class);

    @Inject
    ReservationHandler reservationHandler;

    @Incoming("reservation-in")
    @Blocking
    @Retry(maxRetries = 3, delay = 1, delayUnit = ChronoUnit.SECONDS, abortOn = UnprocessableMessageException.class)
    public void receive(ReservationMessage message) {
        LOG.infof("RESERVATION_RECEIVED %s", message == null ? "null payload (tombstone)" : message);
        rejectUnprocessable(message);
        switch (Reservation.parse(message.name(), message.persons())) {
            case Reservation reservation -> reservationHandler.accept(reservation);
            case ParsedReservation.Invalid invalid -> LOG.warnf("RESERVATION_INVALID %s: %s", message, FieldViolation.of(invalid.violations()));
        }
    }

    private static void rejectUnprocessable(ReservationMessage message) {
        if (message == null) {
            throw new UnprocessableMessageException("null payload (tombstone)");
        }
    }
}
