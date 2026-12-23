package io.github.svene.ttascaffolder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The render context, the one place with logic: templates only use what is in here. A state is the
 * Choices cut off after one step ({@code upTo}); every step after it counts as not chosen.
 */
public final class Model {

    private Model() {
    }

    /** The steps rendered for the state that ends at {@code upTo}, in chain order. */
    public static List<Step> layers(Choices c, Step upTo) {
        return Step.chosen(c).stream().filter(s -> s.ordinal() <= upTo.ordinal()).toList();
    }

    public static Map<String, Object> model(Choices c, Step upTo, String scaffolderVersion) {
        List<Step> layers = layers(c, upTo);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("scaffolderVersion", scaffolderVersion);
        m.put("groupId", c.groupId());
        m.put("artifactId", c.artifactId());
        m.put("dnsName", dnsName(c.artifactId()));
        m.put("package", c.pkg());
        m.put("pkgPath", c.pkg().replace('.', '/'));
        // with its braces: a template cannot write them, "{" before "{{package}}" would be a triple mustache
        m.put("numberMessage", "{" + c.pkg() + ".Number.message}");
        // the quotes of a MessageFormat 2 variant, ".match $n one {{…}} * {{…}}", which are Mustache's own
        m.put("mf2Open", "{{");
        m.put("mf2Close", "}}");
        m.put("triptych", layers.contains(Step.TRIPTYCH));
        m.put("kafka", layers.contains(Step.KAFKA));
        m.put("avro", layers.contains(Step.AVRO));
        // the Choices file's key; the templates use the booleans that follow
        m.put("ui", layers.stream().flatMap(l -> Ui.of(l.layer).stream()).findFirst().orElse(Ui.NONE).value);
        m.put("htmxHono", layers.contains(Step.HTMX_HONO));
        m.put("honoInFront", layers.contains(Step.HONO_IN_FRONT));
        boolean honoBehind = layers.contains(Step.HONO_BEHIND);
        m.put("honoBehind", honoBehind);
        boolean jablona = layers.contains(Step.JABLONA);
        m.put("jablona", jablona);
        // the templates are Hono's, in TypeScript: every HTML UI but Jablona
        m.put("honoTemplates", layers.stream().anyMatch(s -> s.templateDirs().contains(Step.SHARED_HONO_TEMPLATES)));
        // Hono on Node renders, in the module ui-hono: Hono in front or Hono behind
        boolean uiHono = layers.stream().anyMatch(s -> s.templateDirs().contains(Step.SHARED_UI_HONO));
        m.put("uiHono", uiHono);
        // a server renders the HTML: every HTML UI but htmx + Hono
        m.put("serverHtml", uiHono || jablona);
        // Quarkus answers the Page URLs with HTML: Hono behind or Jablona
        m.put("quarkusPages", layers.stream().anyMatch(s -> s.templateDirs().contains(Step.SHARED_QUARKUS_PAGES)));
        // Quarkus is the only server to start
        m.put("oneServer", jablona || layers.contains(Step.HTMX_HONO));
        // what ui-hono is called in texts, and the class with its conventions; both empty without it
        m.put("honoServer", !uiHono ? "" : honoBehind ? "Render server" : "Front server");
        m.put("honoConventionsTest", !uiHono ? "" : honoBehind ? "HonoBehindConventionsTest" : "HonoInFrontConventionsTest");
        // the server that renders the HTML, for texts that hold for each UI with one; empty for htmx + Hono
        m.put("htmlServer", jablona ? "server" : m.get("honoServer"));
        // folders of files that UIs share but keep in different places; browserModule is empty without a module for them
        m.put("browserModule", uiHono ? "ui-hono" : jablona ? "ui-browser" : "");
        m.put("htmxExtensionsDir", jablona ? "ui-browser/browser" : "inbound-http-json-vm/src/main/java/" + m.get("pkgPath") + "/cross/htmlrender/infra");
        // Jablona reads the Message catalogs from the class path
        m.put("messagesDir", jablona ? "inbound-http-json-vm/src/main/resources/messages" : "inbound-http-json-vm/src/main/messages");
        m.put("httpJsonVm", layers.stream().anyMatch(s -> s.templateDirs().contains(Step.SHARED_JSON_VM)));
        m.put("validation", layers.contains(Step.VALIDATION));
        m.put("openapi", layers.contains(Step.OPENAPI));
        m.put("playwright", layers.contains(Step.PLAYWRIGHT));
        m.put("layers", layers.stream().flatMap(s -> s.templateDirs().stream()).toList());
        return m;
    }

    /** The model of the full run: the state after its last step. */
    public static Map<String, Object> model(Choices c, String scaffolderVersion) {
        return model(c, Step.PLAYWRIGHT, scaffolderVersion);
    }

    /** The artifactId as a name Kubernetes and Docker accept: lower case, with '-' for '_' and '.'. */
    static String dnsName(String artifactId) {
        String name = artifactId.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return name.isEmpty() ? "app" : name;
    }
}
