package org.acme.shop.devsupport;

// Provenance: svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech@b2f8493 app-server/.../devsupport/ArchitectureTest.java (triptych rules only); owned by this project from here on.

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.acme.shop.devsupport.TriptychArchitecture.triptychArchitecture;

import com.tngtech.archunit.ArchConfiguration;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaConstructorCall;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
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
import java.util.stream.Stream;

/**
 * Checks this project's "Triptych" architecture (see {@link TriptychArchitecture}). The Maven module graph
 * already enforces the hexagonal layering (core depends on no adapter module, adapters not on each other), but
 * it cannot see across features inside the shared core module, nor stop an inbound adapter from injecting an SPI.
 * Those two concerns are checked here, and the error rules: every error of {@code inbound-http-jsonapi} and of
 * {@code inbound-http-json-vm} is problem details from {@code ProblemResponse} ({@code inbound-http-problem}),
 * and every receiver of the JSON API that reads a body answers an unreadable one.
 * <p>
 * Every module reaches app-server as a JAR dependency, so the scan must include project JARs: the predefined
 * DO_NOT_INCLUDE_JARS option would leave only app-server's own classes and make every rule vacuous.
 */
class ArchitectureTest {
	private static final String PKG_ROOT = "org.acme.shop";
	private static final String PKG_ROOT_PATH = "/" + PKG_ROOT.replace('.', '/') + "/";
	private static final Pattern INBOUND_MODULE_PATH = Pattern.compile("/inbound-[^/]+/");
	private static final Pattern JSON_API_MODULE_PATH = Pattern.compile("/inbound-http-jsonapi/");
	private static final Pattern JSON_VM_MODULE_PATH = Pattern.compile("/inbound-http-json-vm/");
	private static final String PROBLEM_RESPONSE = PKG_ROOT + ".cross.problem.ProblemResponse";
	private static final String PROBLEM_JSON = "application/problem+json";

	private static final String SERVER_EXCEPTION_MAPPER = "org.jboss.resteasy.reactive.server.ServerExceptionMapper";
	private static final String MISMATCHED_INPUT = "com.fasterxml.jackson.databind.exc.MismatchedInputException";
	private static final String WEB_APPLICATION_EXCEPTION = "jakarta.ws.rs.WebApplicationException";
	private static final List<String> BODY_METHODS = List.of("jakarta.ws.rs.POST", "jakarta.ws.rs.PUT", "jakarta.ws.rs.PATCH");

	/** Skips third-party JARs during the scan; project JARs (core, every adapter module) stay included. */
	private static final ImportOption EXCLUDE_THIRD_PARTY_JARS =
		location -> !location.isJar() || location.contains(PKG_ROOT_PATH);

	/**
	 * Packages cannot tell modules apart (all of them share the feature/cross packages), so the module is taken
	 * from the class file's location: {@code .../inbound-x/target/classes/...}, {@code .../inbound-x/target/inbound-x-<v>.jar!/...}
	 * or {@code .../inbound-x/<v>/inbound-x-<v>.jar!/...} in the local repository.
	 */
	private static final DescribedPredicate<JavaClass> RESIDE_IN_INBOUND_MODULE = DescribedPredicate.describe(
		"reside in an inbound-* module",
		javaClass -> javaClass.getSource()
			.map(source -> INBOUND_MODULE_PATH.matcher(source.getUri().toString()).find())
			.orElse(false)
	);

	private static final DescribedPredicate<JavaClass> RESIDE_IN_JSON_API_MODULE = resideIn("inbound-http-jsonapi", JSON_API_MODULE_PATH);
	private static final DescribedPredicate<JavaClass> RESIDE_IN_JSON_VM_MODULE = resideIn("inbound-http-json-vm", JSON_VM_MODULE_PATH);

	/**
	 * A class (not an interface) that has, or implements an interface that has, a {@code @POST}, {@code @PUT} or
	 * {@code @PATCH} method with a parameter that has no JAX-RS annotation: the request body. A Receiver that
	 * implements a generated Contract takes these annotations from it.
	 */
	private static final DescribedPredicate<JavaClass> READ_A_REQUEST_BODY = DescribedPredicate.describe(
		"read a request body",
		javaClass -> !javaClass.isInterface() && Stream.concat(Stream.of(javaClass), javaClass.getAllRawInterfaces().stream())
			.flatMap(type -> type.getMethods().stream())
			.filter(method -> BODY_METHODS.stream().anyMatch(method::isAnnotatedWith))
			.flatMap(method -> method.getParameters().stream())
			.anyMatch(parameter -> parameter.getAnnotations().stream()
				.map(annotation -> annotation.getRawType().getName())
				.noneMatch(name -> name.startsWith("jakarta.ws.rs.") || name.startsWith("org.jboss.resteasy.reactive.")))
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

	@Test
	void triptych_architecture_is_respected() {
		triptychArchitecture(PKG_ROOT).check(importedClasses);
	}

	/**
	 * Inbound adapters drive the domain through a {@code *Handler} only, never through an outbound port: a
	 * receiver injecting an SPI would compile (SPIs live in core, which every inbound module depends on) and CDI
	 * would hand it the outbound adapter directly, bypassing the use case. Covers every class of an inbound-*
	 * module, not just {@code *Receiver}s, so a helper a receiver delegates to cannot slip through.
	 */
	@Test
	void inbound_adapters_do_not_use_spis() {
		noClasses().that(RESIDE_IN_INBOUND_MODULE)
			.should().dependOnClassesThat().haveSimpleNameEndingWith("SPI")
			.because("inbound adapters must go through a Handler, not bypass it via an outbound port")
			.check(importedClasses);
	}

	private static DescribedPredicate<JavaClass> resideIn(String module, Pattern modulePath) {
		return DescribedPredicate.describe(
			"reside in " + module,
			javaClass -> javaClass.getSource()
				.map(source -> modulePath.matcher(source.getUri().toString()).find())
				.orElse(false)
		);
	}

	/**
	 * The JSON API answers errors with one shape, problem details, and one log line, from {@code ProblemResponse}.
	 * Sees {@code Response.Status.BAD_REQUEST} and {@code CONFLICT}, {@code BadRequestException} and the string
	 * {@code "application/problem+json"}; a literal {@code status(400)} is not seen.
	 */
	@Test
	void json_api_answers_errors_through_problem_response() {
		answerErrorsThroughProblemResponse(RESIDE_IN_JSON_API_MODULE,
			"an error of the JSON API comes from ProblemResponse, which logs the <OP>_… event and answers problem details");
	}

	/**
	 * A failed Action of the view-model module answers the same problem details as the JSON API, from
	 * {@code ProblemResponse}; the browser's form-problems extension shows them on the form's fields. Sees what
	 * {@link #json_api_answers_errors_through_problem_response} sees.
	 */
	@Test
	void json_vm_answers_errors_through_problem_response() {
		answerErrorsThroughProblemResponse(RESIDE_IN_JSON_VM_MODULE,
			"a failed Action answers problem details from ProblemResponse, which logs the <OP>_FORM_INVALID event");
	}

	private void answerErrorsThroughProblemResponse(DescribedPredicate<JavaClass> module, String reason) {
		noClasses().that(module).and().doNotHaveFullyQualifiedName(PROBLEM_RESPONSE).and().areNotInterfaces()
			.should().accessFieldWhere(DescribedPredicate.describe(
				"Response.Status.BAD_REQUEST or CONFLICT",
				(JavaFieldAccess access) -> access.getTargetOwner().isEquivalentTo(jakarta.ws.rs.core.Response.Status.class)
					&& List.of("BAD_REQUEST", "CONFLICT").contains(access.getName())))
			.orShould().callConstructorWhere(DescribedPredicate.describe(
				"a constructor of BadRequestException",
				(JavaConstructorCall call) -> call.getTargetOwner().isAssignableTo(jakarta.ws.rs.BadRequestException.class)))
			.orShould(nameTheProblemJsonMediaType())
			.because(reason)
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
			.because("an unreadable body is answered by JsonInputErrors through ProblemResponse.invalidInput")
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
}
