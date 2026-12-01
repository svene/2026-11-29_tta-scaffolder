package org.acme.shop.cross.jsonapi;

import org.acme.shop.cross.validation.FieldViolation;
import jakarta.validation.ConstraintViolation;

import java.util.List;
import java.util.Set;

/** One entry of a 400's body, {@code [{"field": ..., "message": ...}]}: shared by every receiver of the JSON API. */
public record ViolationJson(String field, String message) {

    /** A {@code parse()}'s violations as the 400's body, sorted by field, then message. */
    public static List<ViolationJson> of(Set<? extends ConstraintViolation<?>> violations) {
        return FieldViolation.of(violations).stream()
            .map(v -> new ViolationJson(v.field(), v.message()))
            .toList();
    }
}
