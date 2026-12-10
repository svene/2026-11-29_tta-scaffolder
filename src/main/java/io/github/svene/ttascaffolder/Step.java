package io.github.svene.ttascaffolder;

import java.util.Arrays;
import java.util.List;

/** One step of the chain: a template layer and the commit it produces, in chain order. */
public enum Step {
    BARE("bare", "Bare project"),
    TRIPTYCH("triptych", "Triptych"),
    KAFKA("kafka", "Kafka"),
    HTMX_HONO("htmx-hono", "htmx + Hono"),
    VALIDATION("validation", "Validation"),
    OPENAPI("openapi", "OpenAPI"),
    PLAYWRIGHT("playwright", "Playwright");

    /** Quarkus version of generated projects; a literal in the bare parent pom, repeated here for the commit message. */
    public static final String QUARKUS_VERSION = "3.40.1.2";

    public final String layer;
    public final String label;

    Step(String layer, String label) {
        this.layer = layer;
        this.label = label;
    }

    public String commitMessage(Choices c) {
        return switch (this) {
            case BARE -> "Bare project " + c.artifactId() + " (Quarkus " + QUARKUS_VERSION + ", Java " + c.java() + ")";
            case TRIPTYCH -> "Apply triptych architecture";
            case KAFKA -> "Add Kafka (inbound-kafka, outbound-kafka)";
            case HTMX_HONO -> "Add htmx + Hono frontend";
            case VALIDATION -> "Apply validation";
            case OPENAPI -> "Apply OpenAPI";
            case PLAYWRIGHT -> "Add Playwright browser tests";
        };
    }

    public boolean chosenIn(Choices c) {
        return switch (this) {
            case BARE, TRIPTYCH -> true;
            case KAFKA -> c.kafka();
            case HTMX_HONO -> c.htmxHono();
            case VALIDATION -> c.validation();
            case OPENAPI -> c.openapi();
            case PLAYWRIGHT -> c.playwright();
        };
    }

    /** The steps a run makes, one commit each. */
    public static List<Step> chosen(Choices c) {
        return Arrays.stream(values()).filter(s -> s.chosenIn(c)).toList();
    }
}
