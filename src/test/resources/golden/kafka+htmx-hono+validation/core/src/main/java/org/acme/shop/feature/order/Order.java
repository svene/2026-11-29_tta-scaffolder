package org.acme.shop.feature.order;

import io.github.svene.tta.validation.DomainValue;
import io.github.svene.tta.validation.TextForm;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * A domain value in the "parse, don't validate" shape: the constraints sit on the components, once, and an
 * {@code Order} exists only if they hold. Untrusted input goes through {@link #parse(String, int)} or
 * {@link #parse(String, String)}, which return either an {@code Order} or a {@link ParsedOrder.Invalid};
 * {@code ValidationArchitectureTest} stops inbound modules from calling the constructor. tta-validation-processor
 * generates {@code ParsedOrder} and {@code OrderConstraints} from the annotations at each build.
 */
@DomainValue
public record Order(@NotBlank String item, @Positive int quantity) implements ParsedOrder {

    /** For trusted data only: throws {@link IllegalArgumentException} with every violation. */
    public Order {
        OrderConstraints.requireValid(item, quantity);
    }

    /**
     * The text form, e.g. a form field or a JSON string: what {@link #parse(String, String)} checks before it converts.
     * Never invoked. {@code quantity} is a number of at most 9 digits, so it always fits an {@code int}; a blank one passes
     * {@code @Pattern} on purpose, so it is reported only as "must not be blank".
     * The message of {@code @Pattern} is a key, so that the violation has a Message code; its English text is in
     * {@code ValidationMessages.properties}.
     */
    @TextForm
    private Order(@NotBlank String item,
            @NotBlank @Pattern(regexp = "\\s*([+-]?\\d{1,9}\\s*)?", message = "{org.acme.shop.Number.message}") String quantity) {
        this(item, Integer.parseInt(quantity.trim()));
    }

    public static ParsedOrder parse(String item, int quantity) {
        return OrderConstraints.parse(item, quantity);
    }

    /** Checks the text form, converts, then applies the same constraints as {@link #parse(String, int)}. */
    public static ParsedOrder parse(String item, String quantity) {
        return OrderConstraints.parse(item, quantity);
    }
}
