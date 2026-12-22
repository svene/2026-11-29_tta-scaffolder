package io.github.svene.ttascaffolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.lang.model.SourceVersion;

/**
 * The answers that define a new project. All are required; {@link Partial} holds them while they are
 * still being collected from flags, a Choices file and prompts.
 */
public record Choices(String groupId, String artifactId, String pkg,
                      boolean kafka, boolean avro, boolean htmxHono, boolean honoInFront, boolean honoBehind, boolean validation, boolean openapi,
                      boolean playwright) {

    /** The HTML UIs exclude each other. */
    static final String ONE_HTML_UI = "htmx-hono, hono-in-front and hono-behind are HTML UIs that exclude each other";
    /** Hono behind is being added in steps (issue #98): not yet with these two. */
    static final String HONO_BEHIND_NOT_YET = "hono-behind does not work with openapi or playwright yet";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_.-]+");

    public Choices {
        requireValid(validId(groupId), "group-id");
        requireValid(validId(artifactId), "artifact-id");
        requireValid(validPackage(pkg), "package");
        if (htmlUis(htmxHono, honoInFront, honoBehind) > 1) throw new IllegalArgumentException(ONE_HTML_UI);
        if (honoBehind && (openapi || playwright)) throw new IllegalArgumentException(HONO_BEHIND_NOT_YET);
        if (playwright && !htmxHono && !honoInFront) throw new IllegalArgumentException("playwright needs htmx-hono or hono-in-front");
        if (avro && !kafka) throw new IllegalArgumentException("avro needs kafka");
    }

    /** How many of the HTML UIs are chosen. */
    static int htmlUis(boolean htmxHono, boolean honoInFront, boolean honoBehind) {
        return (htmxHono ? 1 : 0) + (honoInFront ? 1 : 0) + (honoBehind ? 1 : 0);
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
        public Boolean htmxHono;
        public Boolean honoInFront;
        public Boolean honoBehind;
        public Boolean validation;
        public Boolean openapi;
        public Boolean playwright;

        /** Copies every non-null value of {@code over} onto this. */
        public Partial override(Partial over) {
            if (over.groupId != null) groupId = over.groupId;
            if (over.artifactId != null) artifactId = over.artifactId;
            if (over.pkg != null) pkg = over.pkg;
            if (over.kafka != null) kafka = over.kafka;
            if (over.avro != null) avro = over.avro;
            if (over.htmxHono != null) htmxHono = over.htmxHono;
            if (over.honoInFront != null) honoInFront = over.honoInFront;
            if (over.honoBehind != null) honoBehind = over.honoBehind;
            if (over.validation != null) validation = over.validation;
            if (over.openapi != null) openapi = over.openapi;
            if (over.playwright != null) playwright = over.playwright;
            return this;
        }

        /** The Avro channel is a Kafka channel: only a question unless Kafka got a no; otherwise it is simply off. */
        boolean avroNeeded() {
            return !Boolean.FALSE.equals(kafka);
        }

        /** Hono in front is another HTML UI: only a question after a no to htmx + Hono; otherwise it is simply off. */
        boolean honoInFrontNeeded() {
            return !Boolean.TRUE.equals(htmxHono);
        }

        /** Hono behind is the third HTML UI: only a question after a no to the other two; otherwise it is simply off. */
        boolean honoBehindNeeded() {
            return honoInFrontNeeded() && !Boolean.TRUE.equals(honoInFront);
        }

        /** OpenAPI does not work with Hono behind yet: then it is simply off. */
        boolean openapiNeeded() {
            return !Boolean.TRUE.equals(honoBehind);
        }

        /**
         * Playwright tests an HTML UI: only a question unless htmx + Hono and Hono in front got a no; otherwise it is
         * simply off. It does not work with Hono behind yet.
         */
        boolean playwrightNeeded() {
            return !Boolean.TRUE.equals(honoBehind) && !(Boolean.FALSE.equals(htmxHono) && Boolean.FALSE.equals(honoInFront));
        }

        /** The given values that are invalid together or on their own, as usage-error messages. */
        public List<String> problems() {
            List<String> l = new ArrayList<>();
            check(l, "--group-id", groupId == null ? null : validId(groupId));
            check(l, "--artifact-id", artifactId == null ? null : validId(artifactId));
            check(l, "--package", pkg == null ? null : validPackage(pkg));
            if (Boolean.TRUE.equals(avro) && Boolean.FALSE.equals(kafka))
                l.add("--avro needs --kafka: the Avro channel is a Kafka channel");
            List<String> uis = new ArrayList<>();
            if (Boolean.TRUE.equals(htmxHono)) uis.add("--htmx-hono");
            if (Boolean.TRUE.equals(honoInFront)) uis.add("--hono-in-front");
            if (Boolean.TRUE.equals(honoBehind)) uis.add("--hono-behind");
            if (uis.size() > 1)
                l.add(String.join(" and ", uis) + " are HTML UIs that exclude each other; choose one, and pass --no-... for the others");
            if (Boolean.TRUE.equals(honoBehind) && Boolean.TRUE.equals(openapi))
                l.add("--hono-behind does not work with --openapi yet; pass --no-openapi");
            if (Boolean.TRUE.equals(honoBehind) && Boolean.TRUE.equals(playwright))
                l.add("--hono-behind does not work with --playwright yet; pass --no-playwright");
            if (Boolean.TRUE.equals(playwright) && !Boolean.TRUE.equals(honoBehind) && Boolean.FALSE.equals(htmxHono) && Boolean.FALSE.equals(honoInFront))
                l.add("--playwright needs --htmx-hono or --hono-in-front: Playwright tests the HTML UI");
            return l;
        }

        private static void check(List<String> l, String flag, String problem) {
            if (problem != null) l.add(flag + ": " + problem);
        }

        /** The flags still missing, in question order, as the missing-Choices error lists them. */
        public List<String> missingFlags() {
            List<String> l = new ArrayList<>();
            if (artifactId == null) l.add("--artifact-id <artifact-id>");
            if (groupId == null) l.add("--group-id <group-id>");
            if (pkg == null) l.add("--package <package>");
            if (kafka == null) l.add("--kafka | --no-kafka");
            if (avro == null && avroNeeded()) l.add("--avro | --no-avro");
            if (htmxHono == null) l.add("--htmx-hono | --no-htmx-hono");
            if (honoInFront == null && honoInFrontNeeded()) l.add("--hono-in-front | --no-hono-in-front");
            if (honoBehind == null && honoBehindNeeded()) l.add("--hono-behind | --no-hono-behind");
            if (validation == null) l.add("--validation | --no-validation");
            if (openapi == null && openapiNeeded()) l.add("--openapi | --no-openapi");
            if (playwright == null && playwrightNeeded()) l.add("--playwright | --no-playwright");
            return l;
        }

        public Choices complete() {
            return new Choices(groupId, artifactId, pkg, kafka, avro != null ? avro : false, htmxHono,
                    honoInFront != null ? honoInFront : false, honoBehind != null ? honoBehind : false, validation, openapi != null ? openapi : false, playwright != null ? playwright : false);
        }
    }

    /**
     * The command that repeats this run without questions: given values filled in, missing ones as
     * placeholders.
     */
    public static String command(String dir, Partial c) {
        StringBuilder sb = new StringBuilder("tta ").append(dir);
        sb.append(" --artifact-id ").append(c.artifactId != null ? c.artifactId : "<artifact-id>");
        sb.append(" --group-id ").append(c.groupId != null ? c.groupId : "<group-id>");
        sb.append(" --package ").append(c.pkg != null ? c.pkg : "<package>");
        flag(sb, "kafka", c.kafka);
        if (c.avroNeeded()) flag(sb, "avro", c.avro);
        flag(sb, "htmx-hono", c.htmxHono);
        if (c.honoInFrontNeeded()) flag(sb, "hono-in-front", c.honoInFront);
        if (c.honoBehindNeeded()) flag(sb, "hono-behind", c.honoBehind);
        flag(sb, "validation", c.validation);
        if (c.openapiNeeded()) flag(sb, "openapi", c.openapi);
        if (c.playwrightNeeded()) flag(sb, "playwright", c.playwright);
        return sb.toString();
    }

    private static void flag(StringBuilder sb, String name, Boolean v) {
        sb.append(v == null ? " --[no-]" : v ? " --" : " --no-").append(name);
    }

    public Partial toPartial() {
        Partial p = new Partial();
        p.groupId = groupId;
        p.artifactId = artifactId;
        p.pkg = pkg;
        p.kafka = kafka;
        p.avro = avro;
        p.htmxHono = htmxHono;
        p.honoInFront = honoInFront;
        p.honoBehind = honoBehind;
        p.validation = validation;
        p.openapi = openapi;
        p.playwright = playwright;
        return p;
    }
}
