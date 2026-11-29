// PROTOTYPE (throwaway) for the ticket "TypeScript or Kotlin: render the parent pom head-to-head".
// Run: bun prototype-render/ts/render.ts   → writes prototype-render/out/ts/{none,full}/...

import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";

// ---------------------------------------------------------------------------
// Helper layer (~30 lines). A tagged template sees static text and values
// separately, so it can do what a plain string cannot:
//   1. dedent the template by its static indentation (write templates indented in code)
//   2. indent every line of a multi-line value to the column where its ${} sits
//   3. drop a line that holds only a ${} whose value is false/null/""/[]
//   4. arrays are joined with newlines (so lists render one item per line)
// `\${` and `\`` are the only escapes; everything else is raw (Java's "\\d" stays "\\d").
// ---------------------------------------------------------------------------
type Value = string | false | null | undefined | Value[];
const HOLE = "\u0000";

function flat(v: Value): string {
  if (Array.isArray(v)) return v.map(flat).filter((s) => s !== "").join("\n");
  return v ? v : "";
}

export function t(strings: TemplateStringsArray, ...values: Value[]): string {
  const text = strings.raw.map((s) => s.replace(/\\([`$])/g, "$1")).join(HOLE);
  const lines = text.split("\n");
  if (lines[0].trim() === "") lines.shift();
  if (lines.length && lines[lines.length - 1].trim() === "") lines.pop();
  const indent = Math.min(...lines.filter((l) => l.trim() !== "").map((l) => l.match(/^ */)![0].length));
  let i = 0;
  const out: string[] = [];
  for (const raw of lines) {
    const line = raw.slice(Math.min(indent, raw.match(/^ */)![0].length));
    const lead = line.match(/^ */)![0];
    const holes = line.split(HOLE).length - 1;
    const rendered = line.split(HOLE).reduce((acc, part) => acc + flat(values[i++]).split("\n").join("\n" + lead) + part);
    if (holes > 0 && line.trim() === HOLE && rendered.trim() === "") continue;
    out.push(rendered);
  }
  return out.join("\n");
}

// ---------------------------------------------------------------------------
// Choices and templates
// ---------------------------------------------------------------------------
type Choices = {
  groupId: string; artifactId: string; pkg: string;
  kafka: boolean; htmxHono: boolean; validation: boolean;
};

// Order matters: it is the order the Setup guide's chain adds them in.
const adapters = (c: Choices) =>
  ["inbound-http-jsonapi", c.kafka && "inbound-kafka", c.htmxHono && "inbound-http-json-vm"].filter(Boolean) as string[];

const parentPom = (c: Choices) => t`
  <?xml version="1.0" encoding="UTF-8"?>
  <project xmlns="http://maven.apache.org/POM/4.0.0"
           xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
           xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <groupId>${c.groupId}</groupId>
    <artifactId>${c.artifactId}</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <packaging>pom</packaging>

    <name>${c.artifactId}</name>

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
      ${adapters(c).map((m) => `<module>${m}</module>`)}
      <module>app-server</module>
    </modules>

    <dependencyManagement>
      <dependencies>
        <!-- Quarkus BOM: aligns all Quarkus extension versions across every module -->
        <dependency>
          <groupId>\${quarkus.platform.group-id}</groupId>
          <artifactId>\${quarkus.platform.artifact-id}</artifactId>
          <version>\${quarkus.platform.version}</version>
          <type>pom</type>
          <scope>import</scope>
        </dependency>
        <dependency>
          <groupId>org.assertj</groupId>
          <artifactId>assertj-core</artifactId>
          <version>\${assertj.version}</version>
          <scope>test</scope>
        </dependency>
        <dependency>
          <groupId>com.tngtech.archunit</groupId>
          <artifactId>archunit-junit5</artifactId>
          <version>\${archunit.version}</version>
          <scope>test</scope>
        </dependency>

        <!-- Inter-module dependencies: every adapter and app-server depends on core -->
        ${["core", ...adapters(c)].map((m) => t`
          <dependency>
            <groupId>\${project.groupId}</groupId>
            <artifactId>${m}</artifactId>
            <version>\${project.version}</version>
          </dependency>`)}
      </dependencies>
    </dependencyManagement>

    <build>
      <pluginManagement>
        <plugins>
          <plugin>
            <groupId>\${quarkus.platform.group-id}</groupId>
            <artifactId>quarkus-maven-plugin</artifactId>
            <version>\${quarkus.platform.version}</version>
          </plugin>
          <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-compiler-plugin</artifactId>
            <version>\${maven-compiler-plugin.version}</version>
            <configuration>
              <release>\${maven.compiler.release}</release>
              <parameters>true</parameters>
            </configuration>
          </plugin>
          <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-surefire-plugin</artifactId>
            <version>\${maven-surefire-plugin.version}</version>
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
`;

const exampleReceiver = (c: Choices) => t`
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

  ${!c.validation && "import java.util.ArrayList;"}
  import java.util.List;

  /**
   * Inbound adapter of the example slice: translates HTTP requests into calls on {@link ExampleHandler}.
   ${c.validation ? t`
     * Untrusted input becomes an {@link Example} only through {@link Example#parse}; a violation is a 400 with
     * {@code [{"field": ..., "message": ...}]}, never an exception. No {@code @Valid} here: the domain value owns
     * its constraints.` : t`
     * Invalid input is a 400 with {@code [{"field": ..., "message": ...}]}.`}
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
          ${c.validation ? t`
            return switch (Example.parse(request.name(), request.count())) {
                case Example example -> Response.status(Response.Status.CREATED)
                    .entity(new AcceptedJson(exampleHandler.accept(example)))
                    .build();
                case ParsedExample.Invalid invalid -> BadRequest.of(LOG, "EXAMPLE_INVALID", ViolationJson.of(invalid.violations()));
            };` : t`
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
                .build();`}
      }
  }
`;

// ---------------------------------------------------------------------------
const base = { groupId: "org.acme", artifactId: "shop", pkg: "org.acme.shop" };
const sets: Record<string, Choices> = {
  none: { ...base, kafka: false, htmxHono: false, validation: false },
  full: { ...base, kafka: true, htmxHono: true, validation: true },
};
const outRoot = join(import.meta.dir, "..", "out", "ts");
for (const [name, c] of Object.entries(sets)) {
  const files: Record<string, string> = {
    "pom.xml": parentPom(c),
    [`inbound-http-jsonapi/src/main/java/${c.pkg.replaceAll(".", "/")}/feature/example/ExampleReceiver.java`]: exampleReceiver(c),
  };
  for (const [path, body] of Object.entries(files)) {
    const target = join(outRoot, name, path);
    mkdirSync(dirname(target), { recursive: true });
    writeFileSync(target, body + "\n");
    console.log(`${name}: ${path}`);
  }
}
