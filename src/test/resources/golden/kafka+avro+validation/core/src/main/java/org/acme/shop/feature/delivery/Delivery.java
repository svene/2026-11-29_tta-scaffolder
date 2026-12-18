package org.acme.shop.feature.delivery;

import io.github.svene.tta.validation.DomainValue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * A supplier's delivery of a product, the domain value of the Avro channel "deliveries", in the "parse, don't
 * validate" shape. The Avro schema only says "int"; this record says "at least 1". Untrusted input goes through
 * {@link #parse(String, int)}, which returns either a {@code Delivery} or a {@link ParsedDelivery.Invalid};
 * {@code ValidationArchitectureTest} stops inbound modules from calling the constructor. tta-validation-processor
 * generates {@code ParsedDelivery} and {@code DeliveryConstraints} from the annotations at each build.
 */
@DomainValue
public record Delivery(@NotBlank String productName, @Positive int quantity) implements ParsedDelivery {

    /** For trusted data only: throws {@link IllegalArgumentException} with every violation. */
    public Delivery {
        DeliveryConstraints.requireValid(productName, quantity);
    }

    public static ParsedDelivery parse(String productName, int quantity) {
        return DeliveryConstraints.parse(productName, quantity);
    }
}
