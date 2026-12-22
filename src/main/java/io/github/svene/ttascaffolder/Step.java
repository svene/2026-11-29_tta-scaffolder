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
            case HTMX_HONO -> c.htmxHono();
            case HONO_IN_FRONT -> c.honoInFront();
            case HONO_BEHIND -> c.honoBehind();
            case VALIDATION -> c.validation();
            case OPENAPI -> c.openapi();
            case PLAYWRIGHT -> c.playwright();
        };
    }

    /**
     * The template directories this step renders, in order. Usually just {@link #layer}; the HTML UIs share
     * {@code http-json-vm} (the inbound-http-json-vm module: View models, Envelopes, templates, route table) and add
     * their own directory on top. Hono in front and Hono behind take the part of their Node module that does not depend
     * on where Hono runs from {@code ui-hono}.
     */
    public List<String> templateDirs() {
        return switch (this) {
            case HTMX_HONO -> List.of(SHARED_JSON_VM, layer);
            case HONO_IN_FRONT, HONO_BEHIND -> List.of(SHARED_JSON_VM, SHARED_UI_HONO, layer);
            default -> List.of(layer);
        };
    }

    /** The template directory every HTML UI renders: the inbound-http-json-vm module. Not a step of its own. */
    static final String SHARED_JSON_VM = "http-json-vm";
    /** The template directory of a UI rendered by Hono on Node: ui-hono without its server. Not a step of its own. */
    static final String SHARED_UI_HONO = "ui-hono";

    /** The steps a run makes, one commit each. */
    public static List<Step> chosen(Choices c) {
        return Arrays.stream(values()).filter(s -> s.chosenIn(c)).toList();
    }
}
