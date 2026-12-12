package org.acme.shop.feature.delivery;

import jakarta.validation.ConstraintViolation;

import java.util.Set;

/**
 * The result of {@link Delivery#parse}: the {@link Delivery} itself, or {@link Invalid} with every violation.
 * A top-level file of its own: a record cannot implement an interface nested inside itself (cyclic inheritance).
 */
public sealed interface ParsedDelivery permits Delivery, ParsedDelivery.Invalid {

    record Invalid(Set<ConstraintViolation<Delivery>> violations) implements ParsedDelivery {
    }
}
