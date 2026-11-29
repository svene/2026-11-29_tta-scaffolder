///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 25
//DEPS com.samskivert:jmustache:1.16
// PROTOTYPE (throwaway): render the SAME Mustache templates as render.ts, with JMustache under JBang.
// Run: jbang prototype-render/mustache/render.java   → writes prototype-render/out/mustache-jvm/{none,full}/...
// (Plain Java here for a fast first run; Kotlin would call JMustache identically.)

import com.samskivert.mustache.Mustache;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

record Choices(String groupId, String artifactId, String pkg, boolean kafka, boolean htmxHono, boolean validation) {}

// All logic lives here; the templates only see ready-made values, flags and lists.
static Map<String, Object> model(Choices c) {
    var adapters = Stream.of("inbound-http-jsonapi", c.kafka() ? "inbound-kafka" : null, c.htmxHono() ? "inbound-http-json-vm" : null)
        .filter(Objects::nonNull).toList();
    return Map.of("groupId", c.groupId(), "artifactId", c.artifactId(), "pkg", c.pkg(),
        "validation", c.validation(), "adapters", adapters,
        "interModule", Stream.concat(Stream.of("core"), adapters.stream()).toList());
}

void main() throws Exception {
    var dir = Path.of(System.getProperty("user.dir"));
    var tpl = dir.resolve("mustache/templates");
    var compiler = Mustache.compiler().escapeHTML(false);
    var sets = new LinkedHashMap<String, Choices>();
    sets.put("none", new Choices("org.acme", "shop", "org.acme.shop", false, false, false));
    sets.put("full", new Choices("org.acme", "shop", "org.acme.shop", true, true, true));
    for (var e : sets.entrySet()) {
        var c = e.getValue();
        var files = new LinkedHashMap<String, String>();
        files.put("pom.xml", "pom.xml");
        files.put("inbound-http-jsonapi/ExampleReceiver.java",
            "inbound-http-jsonapi/src/main/java/" + c.pkg().replace('.', '/') + "/feature/example/ExampleReceiver.java");
        for (var f : files.entrySet()) {
            var out = compiler.compile(Files.readString(tpl.resolve(f.getKey()))).execute(model(c));
            var target = dir.resolve("out/mustache-jvm/" + e.getKey() + "/" + f.getValue());
            Files.createDirectories(target.getParent());
            Files.writeString(target, out);
            System.out.println(e.getKey() + ": " + f.getValue());
        }
    }
}
