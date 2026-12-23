package io.github.svene.ttascaffolder;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** The HTML UI of a project: one of these, so no two can be combined. */
public enum Ui {
    NONE("none", "no HTML UI"),
    HTMX_HONO("htmx-hono", "htmx + Hono, rendered in the browser"),
    HONO_IN_FRONT("hono-in-front", "rendered by a Hono Front server in front of Quarkus"),
    HONO_BEHIND("hono-behind", "rendered by a Hono Render server behind Quarkus"),
    JABLONA("jablona", "Java templates (Jablona) that render in Quarkus");

    /** Its name in {@code --ui}, in the Choices file and, but for {@link #NONE}, in {@code tta diff --add}. */
    public final String value;
    /** One line for the question. */
    public final String description;

    Ui(String value, String description) {
        this.value = value;
        this.description = description;
    }

    public static Optional<Ui> of(String value) {
        return Arrays.stream(values()).filter(u -> u.value.equals(value)).findFirst();
    }

    /** Every value but {@link #NONE}. */
    static List<Ui> real() {
        return Arrays.stream(values()).filter(u -> u != NONE).toList();
    }

    /** All values, joined by {@code separator}. */
    static String values(String separator) {
        return Arrays.stream(values()).map(u -> u.value).collect(Collectors.joining(separator));
    }

    /** Whether Playwright has something to test; Jablona has no Playwright yet (svene/2026-11-29_tta-scaffolder#116). */
    boolean goesWithPlaywright() {
        return this != NONE && this != JABLONA;
    }

    /** Jablona has no OpenAPI yet (svene/2026-11-29_tta-scaffolder#117). */
    boolean goesWithOpenapi() {
        return this != JABLONA;
    }
}
