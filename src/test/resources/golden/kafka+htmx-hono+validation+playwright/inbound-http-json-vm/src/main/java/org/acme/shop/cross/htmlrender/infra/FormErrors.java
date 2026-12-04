package org.acme.shop.cross.htmlrender.infra;

import org.acme.shop.cross.validation.FieldViolation;
import jakarta.validation.ConstraintViolation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** A {@code parse()}'s violations as a form VM's {@code errors}: shared by every action resource. */
public final class FormErrors {

    private FormErrors() {
    }

    /** Field to message, one message per field: the first by sort order, so the output is stable. */
    public static Map<String, String> of(Set<? extends ConstraintViolation<?>> violations) {
        Map<String, String> errors = new LinkedHashMap<>();
        FieldViolation.of(violations).forEach(v -> errors.putIfAbsent(v.field(), v.message()));
        return errors;
    }
}
