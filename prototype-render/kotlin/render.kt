///usr/bin/env jbang "$0" "$@" ; exit $?
//KOTLIN 2.2.21
// PROTOTYPE (throwaway) for the ticket "TypeScript or Kotlin: render the parent pom head-to-head".
// Run: jbang prototype-render/kotlin/render.kt   → writes prototype-render/out/kotlin/{none,full}/...

import java.io.File

// ---------------------------------------------------------------------------
// Helper layer (~10 lines). Kotlin has no tagged templates: interpolation is finished
// before any helper sees the string, so the helper cannot tell template text from values.
// Consequences:
//   - templates sit at column 0 (trimIndent() would be skewed by the indentation of
//     multi-line values), so they read exactly like the generated file;
//   - every multi-line value states its target indentation explicitly: .indent(n);
//   - a false conditional yields a marker line (OMIT) that render() removes.
// Maven's ${...} needs no escaping: $$""" strings (Kotlin 2.2) interpolate only $${...}.
// ---------------------------------------------------------------------------
const val OMIT = "\u0000OMIT"

fun String.render(): String = removePrefix("\n").removeSuffix("\n").lines().filterNot { it == OMIT }.joinToString("\n")
fun String.indent(n: Int): String = lines().joinToString("\n") { if (it.isEmpty()) it else " ".repeat(n) + it }
fun List<String>.indent(n: Int): String = joinToString("\n").indent(n).ifEmpty { OMIT }
fun on(cond: Boolean, block: () -> String): String = if (cond) block() else OMIT
fun either(cond: Boolean, yes: () -> String, no: () -> String): String = if (cond) yes() else no()

// ---------------------------------------------------------------------------
// Choices and templates
// ---------------------------------------------------------------------------
data class Choices(
    val groupId: String, val artifactId: String, val pkg: String,
    val kafka: Boolean, val htmxHono: Boolean, val validation: Boolean,
)

// Order matters: it is the order the Setup guide's chain adds them in.
fun adapters(c: Choices) = listOfNotNull(
    "inbound-http-jsonapi",
    "inbound-kafka".takeIf { c.kafka },
    "inbound-http-json-vm".takeIf { c.htmxHono },
)

fun parentPom(c: Choices) = $$"""
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>

  <groupId>$${c.groupId}</groupId>
  <artifactId>$${c.artifactId}</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <packaging>pom</packaging>

  <name>$${c.artifactId}</name>

  <properties>
    <maven.compiler.release>25</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <project.reporting.outputEncoding>UTF-8</project.reporting.outputEncoding>

    <quarkus.platform.group-id>io.quarkus.platform</quarkus.platform.group-id>
    <quarkus.platform.artifact-id>quarkus-bom</quarkus.platform.artifact-id>
    <quarkus.platform.version>3.40.1.2</quarkus.platform.version>

    <assertj.version>3.27.7</assertj.version>
    <maven-compiler-plugin.version>3.15.0</maven-compiler-plugin.version>
    <maven-surefire-plugin.version>3.5.6</maven-surefire-plugin.version>
    <archunit.version>1.4.2</archunit.version>
  </properties>

  <modules>
    <module>core</module>
$${adapters(c).map { "<module>$it</module>" }.indent(4)}
    <module>app-server</module>
  </modules>

  <dependencyManagement>
    <dependencies>
      <!-- Quarkus BOM: aligns all Quarkus extension versions across every module -->
      <dependency>
        <groupId>${quarkus.platform.group-id}</groupId>
        <artifactId>${quarkus.platform.artifact-id}</artifactId>
        <version>${quarkus.platform.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>
      <dependency>
        <groupId>org.assertj</groupId>
        <artifactId>assertj-core</artifactId>
        <version>${assertj.version}</version>
        <scope>test</scope>
      </dependency>
      <dependency>
        <groupId>com.tngtech.archunit</groupId>
        <artifactId>archunit-junit5</artifactId>
        <version>${archunit.version}</version>
        <scope>test</scope>
      </dependency>

      <!-- Inter-module dependencies: every adapter and app-server depends on core -->
$${(listOf("core") + adapters(c)).map { interModuleDependency(it) }.indent(6)}
    </dependencies>
  </dependencyManagement>

  <build>
    <pluginManagement>
      <plugins>
        <plugin>
          <groupId>${quarkus.platform.group-id}</groupId>
          <artifactId>quarkus-maven-plugin</artifactId>
          <version>${quarkus.platform.version}</version>
        </plugin>
        <plugin>
          <groupId>org.apache.maven.plugins</groupId>
          <artifactId>maven-compiler-plugin</artifactId>
          <version>${maven-compiler-plugin.version}</version>
          <configuration>
            <release>${maven.compiler.release}</release>
            <parameters>true</parameters>
          </configuration>
        </plugin>
        <plugin>
          <groupId>org.apache.maven.plugins</groupId>
          <artifactId>maven-surefire-plugin</artifactId>
          <version>${maven-surefire-plugin.version}</version>
          <configuration>
            <systemPropertyVariables>
              <java.util.logging.manager>org.jboss.logmanager.LogManager</java.util.logging.manager>
            </systemPropertyVariables>
          </configuration>
        </plugin>
      </plugins>
    </pluginManagement>
  </build>
</project>
""".render()

fun interModuleDependency(artifactId: String) = $$"""
<dependency>
  <groupId>${project.groupId}</groupId>
  <artifactId>$${artifactId}</artifactId>
  <version>${project.version}</version>
</dependency>
""".render()

fun exampleReceiver(c: Choices) = """
package ${c.pkg}.feature.example;

import ${c.pkg}.cross.jsonapi.BadRequest;
import ${c.pkg}.cross.jsonapi.ViolationJson;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

${on(!c.validation) { "import java.util.ArrayList;" }}
import java.util.List;

/**
 * Inbound adapter of the example slice: translates HTTP requests into calls on {@link ExampleHandler}.
${either(c.validation, { """
 * Untrusted input becomes an {@link Example} only through {@link Example#parse}; a violation is a 400 with
 * {@code [{"field": ..., "message": ...}]}, never an exception. No {@code @Valid} here: the domain value owns
 * its constraints.
""".render() }, { """
 * Invalid input is a 400 with {@code [{"field": ..., "message": ...}]}.
""".render() })}
 */
@Path("/api/example")
public class ExampleReceiver {

    private static final Logger LOG = Logger.getLogger(ExampleReceiver.class);

    @Inject
    ExampleHandler exampleHandler;

    public record GreetingJson(String message) {
    }

    /** The wire shape: everything is text, so a non-number count is reported as a violation, not a 400 from Jackson. */
    public record ExampleJson(String name, String count) {
    }

    public record AcceptedJson(String message) {
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public GreetingJson greet(@QueryParam("name") String name) {
        return new GreetingJson(exampleHandler.greet(name));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response accept(ExampleJson request) {
        LOG.infof("EXAMPLE_RECEIVED %s", request);
        if (request == null) {
            return BadRequest.of(LOG, "EXAMPLE_INVALID", List.of(new ViolationJson("body", "must not be empty")));
        }
${either(c.validation, { """
return switch (Example.parse(request.name(), request.count())) {
    case Example example -> Response.status(Response.Status.CREATED)
        .entity(new AcceptedJson(exampleHandler.accept(example)))
        .build();
    case ParsedExample.Invalid invalid -> BadRequest.of(LOG, "EXAMPLE_INVALID", ViolationJson.of(invalid.violations()));
};
""".render().indent(8) }, { """
// A demo check on plain Strings. The validation skill, applied afterwards, replaces it with Example.parse();
// a real feature parses its input into a domain value the same way.
List<ViolationJson> violations = new ArrayList<>();
String count = request.count() == null ? "" : request.count().strip();
if (count.isEmpty()) {
    violations.add(new ViolationJson("count", "must not be blank"));
} else if (!count.matches("[+-]?\\d{1,9}")) {
    violations.add(new ViolationJson("count", "must be a number"));
} else if (Integer.parseInt(count) <= 0) {
    violations.add(new ViolationJson("count", "must be greater than 0"));
}
if (request.name() == null || request.name().isBlank()) {
    violations.add(new ViolationJson("name", "must not be blank"));
}
if (!violations.isEmpty()) {
    return BadRequest.of(LOG, "EXAMPLE_INVALID", violations);
}
return Response.status(Response.Status.CREATED)
    .entity(new AcceptedJson(exampleHandler.accept(new Example(request.name(), Integer.parseInt(count)))))
    .build();
""".render().indent(8) })}
    }
}
""".render()

// ---------------------------------------------------------------------------
fun main() {
    val base = Choices("org.acme", "shop", "org.acme.shop", kafka = false, htmxHono = false, validation = false)
    val sets = mapOf(
        "none" to base,
        "full" to base.copy(kafka = true, htmxHono = true, validation = true),
    )
    val outRoot = File(System.getProperty("user.dir"), "out/kotlin")
    for ((name, c) in sets) {
        val files = mapOf(
            "pom.xml" to parentPom(c),
            "inbound-http-jsonapi/src/main/java/${c.pkg.replace('.', '/')}/feature/example/ExampleReceiver.java" to exampleReceiver(c),
        )
        for ((path, body) in files) {
            val target = File(outRoot, "$name/$path")
            target.parentFile.mkdirs()
            target.writeText(body + "\n")
            println("$name: $path")
        }
    }
}
