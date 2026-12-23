package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.tta.validation.ConstructorValidation;
import io.github.svene.tta.validation.MessageCode;
import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.validation.metadata.ConstraintDescriptor;
import jakarta.validation.metadata.ConstructorDescriptor;
import jakarta.validation.metadata.ParameterDescriptor;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

/**
 * The Field constraints of a form: the Bean Validation constraints on a domain record's canonical constructor, as the
 * input attributes the browser checks before a request is sent. A form view model builds them once,
 * {@code FieldConstraints.of(Reservation.class)}, and its template spreads them with {@code attrs(...)}; the server
 * still checks everything through {@code parse()}.
 * <table>
 *   <caption>The mapping</caption>
 *   <tr><th>Constraint or type</th><th>Attributes</th></tr>
 *   <tr><td>integral type (int, long, Integer, Long)</td><td>type=number, inputmode=numeric, step=1</td></tr>
 *   <tr><td>LocalDate</td><td>type=date</td></tr>
 *   <tr><td>@NotNull, @NotBlank, @NotEmpty</td><td>required</td></tr>
 *   <tr><td>@Min, @Max</td><td>min, max</td></tr>
 *   <tr><td>@Positive, @PositiveOrZero on an integral type</td><td>min=1, min=0</td></tr>
 *   <tr><td>@Size</td><td>minlength, maxlength</td></tr>
 *   <tr><td>@Email</td><td>type=email</td></tr>
 *   <tr><td>@Pattern</td><td>pattern, only if the regex means the same in Java and the browser</td></tr>
 * </table>
 * Other constraints are checked on the server only. The text form, the constructor that {@code parse(String, ...)}
 * validates first, adds no attributes: the input's type covers it.
 * <p>
 * {@link #messages} reads the same constraints once more, as the Message code of each validity state of the browser's
 * Constraint Validation API. Constraints are recognised by their annotation's name: an
 * inbound module declares none and imports none ({@code ValidationArchitectureTest}).
 * <p>
 * {@code @RegisterForReflection}: so that Jackson can write a {@link MessageCode} in a native image; the library that
 * has it knows no Quarkus.
 */
@RegisterForReflection(targets = MessageCode.class)
public final class FieldConstraints {

	private static final String CONSTRAINTS = "jakarta.validation.constraints.";
	private static final Set<Class<?>> INTEGRAL = Set.of(int.class, long.class, Integer.class, Long.class);

	/** The validity state a field is in when its value breaks the attribute. */
	private static final Map<String, String> VALIDITY_STATES = Map.of(
		"required", "valueMissing",
		"min", "rangeUnderflow",
		"max", "rangeOverflow",
		"minlength", "tooShort",
		"maxlength", "tooLong",
		"type", "typeMismatch",
		"pattern", "patternMismatch");

	/**
	 * The regexes a browser reads as Java does: literals, the escapes \d \w \s and of syntax characters, simple
	 * character classes, groups that are not special ({@code (?...)}), alternation, greedy or lazy quantifiers, and
	 * ^ and $ only at the ends. Both anchor the whole value. Anything else (flags, \p{...}, possessive quantifiers,
	 * lookarounds, nested or intersected classes) stays on the server.
	 */
	private static final Pattern BROWSER_SAFE_REGEX;
	static {
		String atom = "(?:[A-Za-z0-9 _,@-]"
			+ "|\\\\[dwsDWS.+*?()\\[\\]{}|^$\\\\/]"
			+ "|\\[\\^?(?:[A-Za-z0-9_]-[A-Za-z0-9_]|[A-Za-z0-9_ ]|\\\\[dws.\\-])+\\]"
			+ "|[.|)]|\\((?!\\?))";
		String quantifier = "(?:[*+?]|\\{\\d+(?:,\\d*)?\\})\\??";
		BROWSER_SAFE_REGEX = Pattern.compile("\\^?(?:" + atom + "(?:" + quantifier + ")?)*\\$?");
	}

	private FieldConstraints() {}

	/** Per component name, in declaration order, its input attributes; every component is present, unmodifiable. */
	public static Map<String, Map<String, String>> of(Class<? extends Record> type) {
		Map<String, Map<String, String>> fields = new LinkedHashMap<>();
		RecordComponent[] components = type.getRecordComponents();
		List<List<ConstraintDescriptor<?>>> constraints = constraints(canonicalConstructor(type));
		for (int i = 0; i < components.length; i++) {
			boolean integral = INTEGRAL.contains(components[i].getType());
			Map<String, String> attributes = new LinkedHashMap<>();
			if (integral) {
				attributes.put("type", "number");
				attributes.put("inputmode", "numeric");
				attributes.put("step", "1");
			}
			if (components[i].getType() == LocalDate.class) {
				attributes.put("type", "date");
			}
			constraints.get(i).forEach(constraint -> add(attributes::put, constraint, integral));
			fields.put(components[i].getName(), Collections.unmodifiableMap(attributes));
		}
		return Collections.unmodifiableMap(fields);
	}

	/**
	 * Per component name, in declaration order, the Message code of each validity state its input can be in
	 * ({@code valueMissing}, {@code rangeUnderflow}, ...): the code of the constraint the attribute comes from, since
	 * {@code min="1"} may be {@code @Positive} or {@code @Min(1)}, which read differently. For a value that is no number
	 * or no date ({@code badInput}, {@code stepMismatch}) it is the code of the text form's {@code @Pattern}. A
	 * constraint whose message is written out has no code, so its state is missing. Every component is present,
	 * unmodifiable.
	 */
	public static Map<String, Map<String, MessageCode>> messages(Class<? extends Record> type) {
		Map<String, Map<String, MessageCode>> fields = new LinkedHashMap<>();
		RecordComponent[] components = type.getRecordComponents();
		List<List<ConstraintDescriptor<?>>> constraints = constraints(canonicalConstructor(type));
		List<List<ConstraintDescriptor<?>>> textConstraints = constraints(textForm(type));
		for (int i = 0; i < components.length; i++) {
			boolean integral = INTEGRAL.contains(components[i].getType());
			Map<String, MessageCode> messages = new LinkedHashMap<>();
			constraints.get(i).forEach(constraint -> add(
				(attribute, value) -> put(messages, VALIDITY_STATES.get(attribute), constraint), constraint, integral));
			if (integral || components[i].getType() == LocalDate.class) {
				textConstraints.get(i).stream().filter(constraint -> nameOf(constraint).equals("Pattern")).forEach(pattern -> {
					put(messages, "badInput", pattern);
					if (integral) put(messages, "stepMismatch", pattern);
				});
			}
			fields.put(components[i].getName(), Collections.unmodifiableMap(messages));
		}
		return Collections.unmodifiableMap(fields);
	}

	private static void put(Map<String, MessageCode> messages, String state, ConstraintDescriptor<?> constraint) {
		MessageCode.of(constraint).ifPresentOrElse(message -> messages.put(state, message), () -> messages.remove(state));
	}

	private static Constructor<?> canonicalConstructor(Class<? extends Record> type) {
		return ConstructorValidation.declaredConstructor(type,
			Arrays.stream(type.getRecordComponents()).map(RecordComponent::getType).toArray(Class<?>[]::new));
	}

	/**
	 * The constructor with one {@code String} per component, which {@code @TextForm} marks; that annotation is gone at
	 * runtime. A record without one, or of strings only, has its canonical constructor here, whose constraints on a
	 * number or a date say nothing about text.
	 */
	private static Constructor<?> textForm(Class<? extends Record> type) {
		Class<?>[] strings = new Class<?>[type.getRecordComponents().length];
		Arrays.fill(strings, String.class);
		return Arrays.stream(type.getDeclaredConstructors())
			.filter(constructor -> Arrays.equals(constructor.getParameterTypes(), strings))
			.findFirst().orElseGet(() -> canonicalConstructor(type));
	}

	/** Per parameter, its constraints in the order of their names. */
	private static List<List<ConstraintDescriptor<?>>> constraints(Constructor<?> constructor) {
		ConstructorDescriptor descriptor = ConstructorValidation.describe(constructor);
		if (descriptor == null) {
			return Collections.nCopies(constructor.getParameterCount(), List.of());
		}
		return descriptor.getParameterDescriptors().stream()
			.map(FieldConstraints::sorted)
			.toList();
	}

	private static List<ConstraintDescriptor<?>> sorted(ParameterDescriptor parameter) {
		return parameter.getConstraintDescriptors().stream()
			.<ConstraintDescriptor<?>>map(constraint -> constraint)
			.sorted(Comparator.comparing(FieldConstraints::nameOf))
			.toList();
	}

	/** Hands the attributes that the constraint stands for to {@code attributes}; none if only the server checks it. */
	private static void add(BiConsumer<String, String> attributes, ConstraintDescriptor<?> constraint, boolean integral) {
		Map<String, Object> values = constraint.getAttributes();
		switch (nameOf(constraint)) {
			case "NotNull", "NotBlank", "NotEmpty" -> attributes.accept("required", "");
			case "Min" -> attributes.accept("min", String.valueOf(values.get("value")));
			case "Max" -> attributes.accept("max", String.valueOf(values.get("value")));
			case "Positive" -> { if (integral) attributes.accept("min", "1"); }
			case "PositiveOrZero" -> { if (integral) attributes.accept("min", "0"); }
			case "Size" -> {
				int min = (Integer) values.get("min");
				int max = (Integer) values.get("max");
				if (min > 0) attributes.accept("minlength", String.valueOf(min));
				if (max < Integer.MAX_VALUE) attributes.accept("maxlength", String.valueOf(max));
			}
			case "Email" -> attributes.accept("type", "email");
			case "Pattern" -> {
				String regexp = (String) values.get("regexp");
				Object flags = values.get("flags");
				boolean noFlags = flags == null || Array.getLength(flags) == 0;
				if (noFlags && BROWSER_SAFE_REGEX.matcher(regexp).matches()) attributes.accept("pattern", regexp);
			}
			default -> { }
		}
	}

	/** The simple name of a standard constraint (NotBlank, say); empty for any other. */
	private static String nameOf(ConstraintDescriptor<?> constraint) {
		String name = constraint.getAnnotation().annotationType().getName();
		return name.startsWith(CONSTRAINTS) ? name.substring(CONSTRAINTS.length()) : "";
	}
}
