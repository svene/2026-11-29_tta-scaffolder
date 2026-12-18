package org.acme.shop.cross.validation;

// Provenance: svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech@b2f8493 core/.../cross/validation/ConstructorValidation.java; owned by this project from here on.

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.metadata.ConstructorDescriptor;

import java.lang.reflect.Constructor;
import java.util.Set;

/**
 * Shared plumbing for the validated domain records (see the "Input validation" link in README.md): each record
 * validates candidate arguments against the parameter constraints of one of its own constructors,
 * without invoking it.
 */
public final class ConstructorValidation {

	/** One validator for all records: building a {@code ValidatorFactory} is expensive, and a {@code Validator} is thread-safe. */
	private static volatile Validator validator;

	private ConstructorValidation() {}

	/**
	 * Created on first use, not in a static initializer: a native image runs static initializers while it is built,
	 * before Quarkus starts, and would keep Hibernate Validator's plain factory, which cannot create constraint
	 * validators in a native image. Two threads may both create one; either is fine.
	 */
	private static Validator validator() {
		Validator v = validator;
		if (v == null) {
			v = Validation.buildDefaultValidatorFactory().getValidator();
			validator = v;
		}
		return v;
	}

	/** Looks up a declared constructor by its parameter types; a missing one is a programming error. */
	public static <T> Constructor<T> declaredConstructor(Class<T> type, Class<?>... parameterTypes) {
		try {
			return type.getDeclaredConstructor(parameterTypes);
		} catch (NoSuchMethodException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Validates {@code args} against {@code constructor}'s parameter constraints, without invoking it. */
	public static <T> Set<ConstraintViolation<T>> validateParameters(Constructor<T> constructor, Object... args) {
		return validator().forExecutables().validateConstructorParameters(constructor, args);
	}

	/** The parameter constraints of {@code constructor}; null if it has none. */
	public static ConstructorDescriptor describe(Constructor<?> constructor) {
		return validator().getConstraintsForClass(constructor.getDeclaringClass())
			.getConstraintsForConstructor(constructor.getParameterTypes());
	}
}
