package io.github.svene.ttascaffolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import javax.lang.model.SourceVersion;

/**
 * The answers that define a new project. All are required; {@link Partial} holds them while they are
 * still being collected from flags, a Choices file and prompts.
 */
public record Choices(String groupId, String artifactId, String pkg,
                      boolean kafka, boolean avro, Ui ui, boolean validation, boolean openapi, boolean playwright) {

    static final String PLAYWRIGHT_NEEDS_UI = "playwright needs htmx-hono, hono-in-front or hono-behind";
    /** Until Jablona has them: svene/2026-11-29_tta-scaffolder#116 (Playwright) and #117 (OpenAPI). */
    static final String JABLONA_ALONE = "jablona does not go with playwright or openapi yet";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_.-]+");

    public Choices {
        requireValid(validId(groupId), "group-id");
        requireValid(validId(artifactId), "artifact-id");
        requireValid(validPackage(pkg), "package");
        Objects.requireNonNull(ui, "ui");
        if (ui == Ui.JABLONA && (playwright || openapi)) throw new IllegalArgumentException(JABLONA_ALONE);
        if (playwright && ui == Ui.NONE) throw new IllegalArgumentException(PLAYWRIGHT_NEEDS_UI);
        if (avro && !kafka) throw new IllegalArgumentException("avro needs kafka");
    }

    private static void requireValid(String problem, String key) {
        if (problem != null) throw new IllegalArgumentException(key + ": " + problem);
    }

    /** {@code null} if valid, else the reason. */
    public static String validId(String v) {
        if (v == null || v.isEmpty()) return "an answer is required";
        if (!ID.matcher(v).matches() || v.equals(".") || v.equals(".."))
            return "use letters, digits, '.', '-' and '_' only";
        return null;
    }

    public static String validPackage(String v) {
        return v != null && SourceVersion.isName(v) ? null : "\"" + v + "\" is not dot-separated Java identifiers";
    }

    /** The package suggested for a group and artifact ID. */
    public static String suggestedPackage(String groupId, String artifactId) {
        return groupId + "." + artifactId.replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
    }

    /** A package answer: one starting with {@code <groupId>.} is the whole package, anything else is appended. */
    public static String packageFromAnswer(String groupId, String answer) {
        return answer.startsWith(groupId + ".") ? answer : groupId + "." + answer;
    }

    /** Choices still being collected; {@code null} means not given yet. */
    public static final class Partial {
        public String groupId;
        public String artifactId;
        public String pkg;
        public Boolean kafka;
        public Boolean avro;
        public Ui ui;
        public Boolean validation;
        public Boolean openapi;
        public Boolean playwright;

        /**
         * Copies every non-null value of {@code over} onto this. A yes to Avro is one to Kafka too, unless {@code over}
         * itself says no to Kafka.
         */
        public Partial override(Partial over) {
            if (over.groupId != null) groupId = over.groupId;
            if (over.artifactId != null) artifactId = over.artifactId;
            if (over.pkg != null) pkg = over.pkg;
            if (over.kafka != null) kafka = over.kafka;
            else if (Boolean.TRUE.equals(over.avro)) kafka = true;
            if (over.avro != null) avro = over.avro;
            if (kafka == null && Boolean.TRUE.equals(avro)) kafka = true;
            if (over.ui != null) ui = over.ui;
            if (over.validation != null) validation = over.validation;
            if (over.openapi != null) openapi = over.openapi;
            if (over.playwright != null) playwright = over.playwright;
            return this;
        }

        /** The Avro channel is a Kafka channel: only a question unless Kafka got a no; otherwise it is simply off. */
        boolean avroNeeded() {
            return !Boolean.FALSE.equals(kafka);
        }

        /** OpenAPI is not a question with a UI that does not go with it; it is simply off then. */
        boolean openapiNeeded() {
            return ui == null || ui.goesWithOpenapi();
        }

        /** Playwright tests an HTML UI: not a question without one, or with one it does not go with; it is simply off then. */
        boolean playwrightNeeded() {
            return ui == null || ui.goesWithPlaywright();
        }

        /** The given values that are invalid together or on their own, as usage-error messages. */
        public List<String> problems() {
            List<String> l = new ArrayList<>();
            check(l, "--group-id", groupId == null ? null : validId(groupId));
            check(l, "--artifact-id", artifactId == null ? null : validId(artifactId));
            check(l, "--package", pkg == null ? null : validPackage(pkg));
            if (Boolean.TRUE.equals(avro) && Boolean.FALSE.equals(kafka))
                l.add("--avro needs Kafka: the Avro channel is a Kafka channel; leave out --no-kafka, or pass --no-avro too");
            if (ui == Ui.JABLONA && Boolean.TRUE.equals(openapi)) l.add("--openapi does not go with --ui jablona yet");
            if (ui == Ui.JABLONA && Boolean.TRUE.equals(playwright)) l.add("--playwright does not go with --ui jablona yet");
            if (ui == Ui.NONE && Boolean.TRUE.equals(playwright))
                l.add("--playwright needs an HTML UI to test: --ui htmx-hono, hono-in-front or hono-behind");
            return l;
        }

        private static void check(List<String> l, String flag, String problem) {
            if (problem != null) l.add(flag + ": " + problem);
        }

        /** The flags of the IDs still missing, in question order. Nothing stands in for these. */
        public List<String> missingIds() {
            List<String> l = new ArrayList<>();
            if (artifactId == null) l.add("--artifact-id <artifact-id>");
            if (groupId == null) l.add("--group-id <group-id>");
            if (pkg == null) l.add("--package <package>");
            return l;
        }

        /** The Technologies and Techniques neither chosen nor declined, and still open, in question order. */
        public List<String> unnamed() {
            List<String> l = new ArrayList<>();
            if (kafka == null) l.add("kafka");
            if (avro == null && avroNeeded()) l.add("avro");
            if (ui == null) l.add("ui");
            if (validation == null) l.add("validation");
            if (openapi == null && openapiNeeded()) l.add("openapi");
            if (playwright == null && playwrightNeeded()) l.add("playwright");
            return l;
        }

        /** Turns off what is {@link #unnamed()}: a non-interactive run cannot ask. */
        public void turnOffUnnamed() {
            if (kafka == null) kafka = false;
            if (avro == null) avro = false;
            if (ui == null) ui = Ui.NONE;
            if (validation == null) validation = false;
            if (openapi == null) openapi = false;
            if (playwright == null) playwright = false;
        }

        public Choices complete() {
            return new Choices(groupId, artifactId, pkg, kafka, avro != null ? avro : false, ui, validation,
                    openapi != null ? openapi : false, playwright != null ? playwright : false);
        }
    }

    /**
     * The command that repeats this run without questions: given values filled in, missing IDs as
     * placeholders. A Technology or Technique not given yet is left out, which means off.
     */
    public static String command(String dir, Partial c) {
        StringBuilder sb = new StringBuilder("tta ").append(dir);
        sb.append(" --artifact-id ").append(c.artifactId != null ? c.artifactId : "<artifact-id>");
        sb.append(" --group-id ").append(c.groupId != null ? c.groupId : "<group-id>");
        sb.append(" --package ").append(c.pkg != null ? c.pkg : "<package>");
        flag(sb, "kafka", c.kafka);
        if (c.avroNeeded()) flag(sb, "avro", c.avro);
        if (c.ui != null) sb.append(" --ui ").append(c.ui.value);
        flag(sb, "validation", c.validation);
        if (c.openapiNeeded()) flag(sb, "openapi", c.openapi);
        if (c.playwrightNeeded()) flag(sb, "playwright", c.playwright);
        return sb.toString();
    }

    private static void flag(StringBuilder sb, String name, Boolean v) {
        if (v != null) sb.append(v ? " --" : " --no-").append(name);
    }

    public Partial toPartial() {
        Partial p = new Partial();
        p.groupId = groupId;
        p.artifactId = artifactId;
        p.pkg = pkg;
        p.kafka = kafka;
        p.avro = avro;
        p.ui = ui;
        p.validation = validation;
        p.openapi = openapi;
        p.playwright = playwright;
        return p;
    }
}
