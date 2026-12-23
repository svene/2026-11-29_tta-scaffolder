package io.github.svene.ttascaffolder;

import java.util.Arrays;
import java.util.List;

/** One step of the chain: a template layer and the commit it produces, in chain order. */
public enum Step {
    BARE("bare", "Bare project"),
    TRIPTYCH("triptych", "Triptych"),
    KAFKA("kafka", "Kafka"),
    AVRO("avro", "Avro"),
    HTMX_HONO("htmx-hono", "htmx + Hono"),
    HONO_IN_FRONT("hono-in-front", "Hono in front"),
    HONO_BEHIND("hono-behind", "Hono behind"),
    JABLONA("jablona", "Jablona"),
    VALIDATION("validation", "Validation"),
    OPENAPI("openapi", "OpenAPI"),
    PLAYWRIGHT("playwright", "Playwright");

    /** Quarkus version of generated projects; a literal in the bare parent pom, repeated here for the commit message. */
    public static final String QUARKUS_VERSION = "3.40.2.1";
    /** Java version of generated projects, the current LTS; a literal in the bare parent pom and .sdkmanrc, repeated here. */
    public static final String JAVA_VERSION = "25";

    public final String layer;
    public final String label;

    Step(String layer, String label) {
        this.layer = layer;
        this.label = label;
    }

    public String commitMessage(Choices c) {
        return switch (this) {
            case BARE -> "Bare project " + c.artifactId() + " (Quarkus " + QUARKUS_VERSION + ", Java " + JAVA_VERSION + ")";
            case TRIPTYCH -> "Apply triptych architecture";
            case KAFKA -> "Add Kafka (inbound-kafka, outbound-kafka)";
            case AVRO -> "Add Avro (Apicurio Registry, external-inbound-kafka)";
            case HTMX_HONO -> "Add htmx + Hono frontend";
            case HONO_IN_FRONT -> "Add Hono in front (ui-hono Front server)";
            case HONO_BEHIND -> "Add Hono behind (ui-hono Render server)";
            case JABLONA -> "Add Jablona (Java templates, ui-browser)";
            case VALIDATION -> "Apply validation";
            case OPENAPI -> "Apply OpenAPI";
            case PLAYWRIGHT -> "Add Playwright browser tests";
        };
    }

    public boolean chosenIn(Choices c) {
        return switch (this) {
            case BARE, TRIPTYCH -> true;
            case KAFKA -> c.kafka();
            case AVRO -> c.avro();
            case HTMX_HONO -> c.ui() == Ui.HTMX_HONO;
            case HONO_IN_FRONT -> c.ui() == Ui.HONO_IN_FRONT;
            case HONO_BEHIND -> c.ui() == Ui.HONO_BEHIND;
            case JABLONA -> c.ui() == Ui.JABLONA;
            case VALIDATION -> c.validation();
            case OPENAPI -> c.openapi();
            case PLAYWRIGHT -> c.playwright();
        };
    }

    /**
     * The template directories this step renders, in order. Usually just {@link #layer}; an HTML UI first renders the
     * ones it shares with other UIs, then its own on top.
     */
    public List<String> templateDirs() {
        return switch (this) {
            case HTMX_HONO -> List.of(SHARED_JSON_VM, SHARED_HONO_TEMPLATES, layer);
            case HONO_IN_FRONT -> List.of(SHARED_JSON_VM, SHARED_HONO_TEMPLATES, SHARED_BROWSER_CODE, SHARED_UI_HONO, layer);
            case HONO_BEHIND -> List.of(SHARED_JSON_VM, SHARED_HONO_TEMPLATES, SHARED_BROWSER_CODE, SHARED_UI_HONO,
                    SHARED_QUARKUS_PAGES, layer);
            case JABLONA -> List.of(SHARED_JSON_VM, SHARED_BROWSER_CODE, SHARED_QUARKUS_PAGES, layer);
            default -> List.of(layer);
        };
    }

    // The shared template directories; none is a step of its own.

    /** Every HTML UI: the Java of inbound-http-json-vm, its spec, the Message catalogs, the two shared htmx extensions. */
    static final String SHARED_JSON_VM = "http-json-vm";
    /** A UI with Hono templates: the TypeScript of inbound-http-json-vm and its build. */
    static final String SHARED_HONO_TEMPLATES = "hono-templates";
    /** A UI whose HTML is rendered on a server: the browser bundle and the vendored assets. */
    static final String SHARED_BROWSER_CODE = "browser-code";
    /** A UI rendered by Hono on Node: ui-hono without its server and without the browser code. */
    static final String SHARED_UI_HONO = "ui-hono";
    /** A UI whose Page URLs Quarkus answers with HTML: the Receiver of the pages and the error pages. */
    static final String SHARED_QUARKUS_PAGES = "quarkus-pages";

    /** The steps a run makes, one commit each. */
    public static List<Step> chosen(Choices c) {
        return Arrays.stream(values()).filter(s -> s.chosenIn(c)).toList();
    }
}
