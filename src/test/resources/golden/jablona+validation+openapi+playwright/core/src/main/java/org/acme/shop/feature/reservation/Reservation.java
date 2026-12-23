package org.acme.shop.feature.reservation;

import io.github.svene.tta.validation.DomainValue;
import io.github.svene.tta.validation.TextForm;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * A domain value in the "parse, don't validate" shape: the constraints sit on the components, once, and a
 * {@code Reservation} exists only if they hold. Untrusted input goes through {@link #parse(String, int)} or
 * {@link #parse(String, String)}, which return either a {@code Reservation} or a {@link ParsedReservation.Invalid};
 * {@code ValidationArchitectureTest} stops inbound modules from calling the constructor. tta-validation-processor
 * generates {@code ParsedReservation} and {@code ReservationConstraints} from the annotations at each build.
 */
@DomainValue
public record Reservation(@NotBlank String name, @Positive int persons) implements ParsedReservation {

    /** For trusted data only: throws {@link IllegalArgumentException} with every violation. */
    public Reservation {
        ReservationConstraints.requireValid(name, persons);
    }

    /**
     * The text form, e.g. a form field or a JSON string: what {@link #parse(String, String)} checks before it converts.
     * Never invoked. {@code persons} is a number of at most 9 digits, so it always fits an {@code int}; a blank one passes
     * {@code @Pattern} on purpose, so it is reported only as "must not be blank".
     * The message of {@code @Pattern} is a key, so that the violation has a Message code; its English text is in
     * {@code ValidationMessages.properties}.
     */
    @TextForm
    private Reservation(@NotBlank String name,
            @NotBlank @Pattern(regexp = "\\s*([+-]?\\d{1,9}\\s*)?", message = "{org.acme.shop.Number.message}") String persons) {
        this(name, Integer.parseInt(persons.trim()));
    }

    public static ParsedReservation parse(String name, int persons) {
        return ReservationConstraints.parse(name, persons);
    }

    /** Checks the text form, converts, then applies the same constraints as {@link #parse(String, int)}. */
    public static ParsedReservation parse(String name, String persons) {
        return ReservationConstraints.parse(name, persons);
    }
}
