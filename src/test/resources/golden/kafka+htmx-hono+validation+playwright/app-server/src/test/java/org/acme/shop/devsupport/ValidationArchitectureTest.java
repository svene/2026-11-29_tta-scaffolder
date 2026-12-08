package org.acme.shop.devsupport;

// Provenance: svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech@b2f8493 app-server/.../devsupport/ArchitectureTest.java (the parse rule only); owned by this project from here on.

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.type;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.ArchConfiguration;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaConstructorCall;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Checks this project's input validation technique, "parse, don't validate" (see the "Input validation" link in
 * README.md): a domain value with constraints implements a {@code Parsed*} sealed interface, and untrusted input
 * reaches it only through its {@code parse(...)}, never through its constructor. The constructor throws on
 * invalid data; calling it at a boundary would turn bad input into a 500 instead of a reported violation. The other
 * rules keep the shape the same everywhere: constraints live on the domain value and are checked by
 * {@code ConstructorValidation}, and every boundary reports violations through the shared mappers.
 * <p>
 * The scan is set up as in {@code ArchitectureTest}: project JARs included, the module taken from the class file's
 * location.
 */
class ValidationArchitectureTest {
	private static final String PKG_ROOT = "org.acme.shop";
	private static final String PKG_ROOT_PATH = "/" + PKG_ROOT.replace('.', '/') + "/";
	private static final Pattern INBOUND_MODULE_PATH = Pattern.compile("/inbound-[^/]+/");
	private static final Pattern JSON_API_MODULE_PATH = Pattern.compile("/inbound-http-jsonapi/");
	private static final String CONSTRUCTOR_VALIDATION = PKG_ROOT + ".cross.validation.ConstructorValidation";
	private static final String PROBLEM_RESPONSE = PKG_ROOT + ".cross.jsonapi.ProblemResponse";
	private static final String PROBLEM_JSON = "application/problem+json";

	private static final String SERVER_EXCEPTION_MAPPER = "org.jboss.resteasy.reactive.server.ServerExceptionMapper";
	private static final String MISMATCHED_INPUT = "com.fasterxml.jackson.databind.exc.MismatchedInputException";
	private static final String WEB_APPLICATION_EXCEPTION = "jakarta.ws.rs.WebApplicationException";
	private static final List<String> BODY_METHODS = List.of("jakarta.ws.rs.POST", "jakarta.ws.rs.PUT", "jakarta.ws.rs.PATCH");

	private static final ImportOption EXCLUDE_THIRD_PARTY_JARS =
		location -> !location.isJar() || location.contains(PKG_ROOT_PATH);

	private static final DescribedPredicate<JavaClass> RESIDE_IN_INBOUND_MODULE = DescribedPredicate.describe(
		"reside in an inbound-* module",
		javaClass -> javaClass.getSource()
			.map(source -> INBOUND_MODULE_PATH.matcher(source.getUri().toString()).find())
			.orElse(false)
	);

	private static final DescribedPredicate<JavaClass> RESIDE_IN_JSON_API_MODULE = DescribedPredicate.describe(
		"reside in inbound-http-jsonapi",
		javaClass -> javaClass.getSource()
			.map(source -> JSON_API_MODULE_PATH.matcher(source.getUri().toString()).find())
			.orElse(false)
	);

	/**
	 * Has a {@code @POST}, {@code @PUT} or {@code @PATCH} method with a parameter that has no JAX-RS annotation:
	 * the request body.
	 */
	private static final DescribedPredicate<JavaClass> READ_A_REQUEST_BODY = DescribedPredicate.describe(
		"read a request body",
		javaClass -> javaClass.getMethods().stream()
			.filter(method -> BODY_METHODS.stream().anyMatch(method::isAnnotatedWith))
			.flatMap(method -> method.getParameters().stream())
			.anyMatch(parameter -> parameter.getAnnotations().stream()
				.map(annotation -> annotation.getRawType().getName())
				.noneMatch(name -> name.startsWith("jakarta.ws.rs.") || name.startsWith("org.jboss.resteasy.reactive.")))
	);

	/** A domain value: implements a {@code Parsed*} interface, but is not that interface's own {@code Invalid}. */
	private static final DescribedPredicate<JavaClass> ARE_PARSED_DOMAIN_VALUES = DescribedPredicate.describe(
		"are domain values that implement a Parsed* interface",
		javaClass -> implementsParsedInterface(javaClass)
			&& javaClass.getEnclosingClass().map(enclosing -> !isParsedInterface(enclosing)).orElse(true)
	);

	JavaClasses importedClasses;

	@BeforeEach
	void beforeEach() {
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForMemberTypes", "0");
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForAccessToTypes", "0");
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForSupertypes", "0");
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForEnclosingTypes", "0");
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForGenericSignatureTypes", "0");

		importedClasses = new ClassFileImporter(List.of(
			ImportOption.Predefined.DO_NOT_INCLUDE_TESTS,
			EXCLUDE_THIRD_PARTY_JARS
		)).importPackages(PKG_ROOT);
	}

	/**
	 * Inbound adapters receive untrusted input, so they build domain values with {@code parse(...)} and switch over
	 * the result. Covers every class of an inbound-* module, so a mapper a receiver delegates to cannot slip through.
	 */
	@Test
	void inbound_adapters_construct_domain_values_only_via_parse() {
		DescribedPredicate<JavaConstructorCall> constructsParsedDomainValue = DescribedPredicate.describe(
			"a constructor of a Parsed* domain value",
			call -> implementsParsedInterface(call.getTargetOwner())
		);
		noClasses().that(RESIDE_IN_INBOUND_MODULE)
			.should().callConstructorWhere(constructsParsedDomainValue)
			.because("untrusted input must go through parse(), see the \"Input validation\" link in README.md")
			.check(importedClasses);
	}

	/**
	 * The domain value owns its constraints. {@code @Valid} or a constraint on a receiver's parameter or its Wire type
	 * would check a second, drifting copy of them, and would answer with Bean Validation's own 400 instead of the
	 * reported violations of {@code parse(...)}.
	 */
	@Test
	void inbound_adapters_declare_no_constraints() {
		noClasses().that(RESIDE_IN_INBOUND_MODULE)
			.should().dependOnClassesThat(resideInAnyPackage("jakarta.validation.constraints..", "org.hibernate.validator.constraints..")
				.or(type(jakarta.validation.Valid.class)))
			.because("constraints sit on the domain value and are checked by its parse(), see the \"Input validation\" link in README.md")
			.check(importedClasses);
	}

	/** Every domain value offers the way in that the inbound rule above demands. */
	@Test
	void domain_values_have_a_static_parse() {
		classes().that(ARE_PARSED_DOMAIN_VALUES)
			.should(declareAStaticParseReturningTheirParsedInterface())
			.because("untrusted input reaches a domain value only through parse(), see the \"Input validation\" link in README.md")
			.check(importedClasses);
	}

	/** One way to check constraints: the annotations on the constructor, read by {@code ConstructorValidation}. */
	@Test
	void domain_values_validate_with_constructor_validation() {
		classes().that(ARE_PARSED_DOMAIN_VALUES)
			.should(callConstructorValidation())
			.because("hand-written checks in parse() drift from the constraints on the components; use ConstructorValidation.validateParameters")
			.check(importedClasses);
	}

	/**
	 * Boundaries turn violations into paths and messages only through {@code FieldViolation.of} (or
	 * {@code FormErrors.of}, which uses it), so every boundary names the values the same way and in the same order.
	 */
	@Test
	void inbound_adapters_map_violations_through_the_shared_mappers() {
		noClasses().that(RESIDE_IN_INBOUND_MODULE)
			.should().accessTargetWhere(DescribedPredicate.describe(
				"a method of ConstraintViolation or of its property path, called or referenced",
				(JavaAccess<?> access) -> access.getTargetOwner().getName().equals("jakarta.validation.ConstraintViolation")
					|| access.getTargetOwner().getName().startsWith("jakarta.validation.Path")))
			.because("violations are mapped by FieldViolation.of or FormErrors.of")
			.check(importedClasses);
	}

	/**
	 * The JSON API answers errors with one shape, problem details, and one log line, from {@code ProblemResponse}.
	 * Sees {@code Response.Status.BAD_REQUEST} and {@code CONFLICT}, {@code BadRequestException} and the string
	 * {@code "application/problem+json"}; a literal {@code status(400)} is not seen.
	 */
	@Test
	void json_api_answers_errors_through_problem_response() {
		noClasses().that(RESIDE_IN_JSON_API_MODULE).and().doNotHaveFullyQualifiedName(PROBLEM_RESPONSE)
			.should().accessFieldWhere(DescribedPredicate.describe(
				"Response.Status.BAD_REQUEST or CONFLICT",
				(JavaFieldAccess access) -> access.getTargetOwner().isEquivalentTo(jakarta.ws.rs.core.Response.Status.class)
					&& List.of("BAD_REQUEST", "CONFLICT").contains(access.getName())))
			.orShould().callConstructorWhere(DescribedPredicate.describe(
				"a constructor of BadRequestException",
				(JavaConstructorCall call) -> call.getTargetOwner().isAssignableTo(jakarta.ws.rs.BadRequestException.class)))
			.orShould(nameTheProblemJsonMediaType())
			.because("an error of the JSON API comes from ProblemResponse, which logs the <OP>_… event and answers problem details")
			.check(importedClasses);
	}

	/** The media type as a string constant in the class's constant pool, e.g. in {@code @Produces} or {@code type(...)}. */
	private static ArchCondition<JavaClass> nameTheProblemJsonMediaType() {
		return new ArchCondition<>("name \"" + PROBLEM_JSON + "\"") {
			@Override
			public void check(JavaClass javaClass, ConditionEvents events) {
				boolean names = javaClass.getSource()
					.map(source -> {
						try (InputStream in = source.getUri().toURL().openStream()) {
							return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).contains(PROBLEM_JSON);
						} catch (IOException e) {
							throw new UncheckedIOException(e);
						}
					})
					.orElse(false);
				events.add(new SimpleConditionEvent(javaClass, names, javaClass.getName()
					+ (names ? " names " : " does not name ") + PROBLEM_JSON));
			}
		};
	}

	/**
	 * A body Jackson cannot read fails before the method runs, so only an exception mapper can answer it. Each
	 * receiver that reads a body declares the two unreadable-body mappers inside the class (a global one would also
	 * catch the HTML modules' errors), so the answer is the same problem details as its invalid branch.
	 */
	@Test
	void json_api_receivers_map_unreadable_bodies() {
		classes().that(RESIDE_IN_JSON_API_MODULE).and(READ_A_REQUEST_BODY)
			.should(declareAServerExceptionMapperFor(MISMATCHED_INPUT))
			.andShould(declareAServerExceptionMapperFor(WEB_APPLICATION_EXCEPTION))
			.because("an unreadable body is answered by JsonInputErrors through ProblemResponse.invalidInput, see the \"Input validation\" link in README.md")
			.check(importedClasses);
	}

	private static ArchCondition<JavaClass> declareAServerExceptionMapperFor(String exceptionType) {
		String simpleName = exceptionType.substring(exceptionType.lastIndexOf('.') + 1);
		return new ArchCondition<>("declare a @ServerExceptionMapper method for " + simpleName) {
			@Override
			public void check(JavaClass javaClass, ConditionEvents events) {
				boolean found = javaClass.getMethods().stream()
					.filter(method -> method.isAnnotatedWith(SERVER_EXCEPTION_MAPPER))
					.anyMatch(method -> method.getRawParameterTypes().stream().anyMatch(type -> type.getName().equals(exceptionType)));
				events.add(new SimpleConditionEvent(javaClass, found, javaClass.getName()
					+ (found ? " declares" : " does not declare") + " a @ServerExceptionMapper method for " + simpleName));
			}
		};
	}

	private static ArchCondition<JavaClass> declareAStaticParseReturningTheirParsedInterface() {
		return new ArchCondition<>("declare a public static parse(...) that returns their Parsed* interface") {
			@Override
			public void check(JavaClass javaClass, ConditionEvents events) {
				boolean found = javaClass.getMethods().stream()
					.filter(method -> method.getName().equals("parse"))
					.filter(method -> method.getModifiers().containsAll(List.of(JavaModifier.PUBLIC, JavaModifier.STATIC)))
					.map(JavaMethod::getRawReturnType)
					.anyMatch(returnType -> isParsedInterface(returnType) && javaClass.isAssignableTo(returnType.getName()));
				events.add(new SimpleConditionEvent(javaClass, found, javaClass.getName()
					+ (found ? " declares" : " does not declare") + " a public static parse(...) returning its Parsed* interface"));
			}
		};
	}

	private static ArchCondition<JavaClass> callConstructorValidation() {
		return new ArchCondition<>("call ConstructorValidation.validateParameters") {
			@Override
			public void check(JavaClass javaClass, ConditionEvents events) {
				boolean found = javaClass.getMethodCallsFromSelf().stream()
					.anyMatch(call -> call.getTargetOwner().getName().equals(CONSTRUCTOR_VALIDATION)
						&& call.getName().equals("validateParameters"));
				events.add(new SimpleConditionEvent(javaClass, found, javaClass.getName()
					+ (found ? " calls" : " does not call") + " ConstructorValidation.validateParameters"));
			}
		};
	}

	private static boolean implementsParsedInterface(JavaClass javaClass) {
		return javaClass.getAllRawInterfaces().stream().anyMatch(ValidationArchitectureTest::isParsedInterface);
	}

	private static boolean isParsedInterface(JavaClass javaClass) {
		return javaClass.isInterface() && javaClass.getSimpleName().startsWith("Parsed");
	}
}
