package org.acme.shop.cross.validation;

// seswdevskills validation skill; owned by this project from here on.

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path.Node;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * One violation of a {@code parse()} as the boundaries report it: the field (the last node of the property path,
 * e.g. {@code count} for {@code Example.count}) and its message. Every receiver maps its {@code Invalid} through
 * {@link #of}, so all boundaries name fields the same way and in the same order.
 */
public record FieldViolation(String field, String message) {

	private static final Comparator<FieldViolation> ORDER =
		Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::message);

	/** The violations sorted by field, then message, so the output is stable. */
	public static List<FieldViolation> of(Set<? extends ConstraintViolation<?>> violations) {
		return violations.stream().map(FieldViolation::of).sorted(ORDER).toList();
	}

	private static FieldViolation of(ConstraintViolation<?> violation) {
		String field = "";
		for (Node node : violation.getPropertyPath()) {
			field = node.getName();
		}
		return new FieldViolation(field, violation.getMessage());
	}
}
