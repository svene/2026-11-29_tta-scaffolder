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
public record Choices(String groupId, String artifactId, String pkg, int java,
                      boolean kafka, boolean htmxHono, boolean honoInFront, boolean validation, boolean openapi,
                      boolean playwright) {

    public static final List<Integer> JAVA_VERSIONS = List.of(21, 25);
    /** Why --openapi and --htmx-hono do not go together yet. */
    static final String OPENAPI_WITH_HTMX_HONO =
            "openapi with htmx-hono comes in a later release; for now choose one of them";
    /** Why --openapi and --hono-in-front do not go together yet. */
    static final String OPENAPI_WITH_HONO_IN_FRONT =
            "openapi with hono-in-front comes in a later release; for now choose one of them";
    /** The two HTML UIs exclude each other. */
    static final String TWO_HTML_UIS = "htmx-hono and hono-in-front are two HTML UIs; choose one of them";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_.-]+");

    public Choices {
        requireValid(validId(groupId), "group-id");
        requireValid(validId(artifactId), "artifact-id");
        requireValid(validPackage(pkg), "package");
        requireValid(validJava(java), "java");
        if (htmxHono && honoInFront) throw new IllegalArgumentException(TWO_HTML_UIS);
        if (playwright && !htmxHono && !honoInFront) throw new IllegalArgumentException("playwright needs htmx-hono or hono-in-front");
        if (openapi && htmxHono) throw new IllegalArgumentException(OPENAPI_WITH_HTMX_HONO);
        if (openapi && honoInFront) throw new IllegalArgumentException(OPENAPI_WITH_HONO_IN_FRONT);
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

    public static String validJava(int v) {
        return JAVA_VERSIONS.contains(v) ? null : "use 21 or 25";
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
        public Integer java;
        public Boolean kafka;
        public Boolean htmxHono;
        public Boolean honoInFront;
        public Boolean validation;
        public Boolean openapi;
        public Boolean playwright;

        /** Copies every non-null value of {@code over} onto this. */
        public Partial override(Partial over) {
            if (over.groupId != null) groupId = over.groupId;
            if (over.artifactId != null) artifactId = over.artifactId;
            if (over.pkg != null) pkg = over.pkg;
            if (over.java != null) java = over.java;
            if (over.kafka != null) kafka = over.kafka;
            if (over.htmxHono != null) htmxHono = over.htmxHono;
            if (over.honoInFront != null) honoInFront = over.honoInFront;
            if (over.validation != null) validation = over.validation;
            if (over.openapi != null) openapi = over.openapi;
            if (over.playwright != null) playwright = over.playwright;
            return this;
        }

        /** Hono in front is the other HTML UI: only a question after a no to htmx + Hono; otherwise it is simply off. */
        boolean honoInFrontNeeded() {
            return !Boolean.TRUE.equals(htmxHono);
        }

        /** Playwright tests an HTML UI: only a question unless both HTML UIs got a no; otherwise it is simply off. */
        boolean playwrightNeeded() {
            return !(Boolean.FALSE.equals(htmxHono) && Boolean.FALSE.equals(honoInFront));
        }

        /** OpenAPI does not go with an HTML UI yet: after a yes to either it is simply off. */
        boolean openapiNeeded() {
            return !Boolean.TRUE.equals(htmxHono) && !Boolean.TRUE.equals(honoInFront);
        }

        /** The given values that are invalid together or on their own, as usage-error messages. */
        public List<String> problems() {
            List<String> l = new ArrayList<>();
            check(l, "--group-id", groupId == null ? null : validId(groupId));
            check(l, "--artifact-id", artifactId == null ? null : validId(artifactId));
            check(l, "--package", pkg == null ? null : validPackage(pkg));
            check(l, "--java", java == null ? null : validJava(java));
            if (Boolean.TRUE.equals(htmxHono) && Boolean.TRUE.equals(honoInFront))
                l.add("--htmx-hono and --hono-in-front are two HTML UIs; pass --no-htmx-hono or --no-hono-in-front");
            if (Boolean.TRUE.equals(playwright) && Boolean.FALSE.equals(htmxHono) && Boolean.FALSE.equals(honoInFront))
                l.add("--playwright needs --htmx-hono or --hono-in-front: Playwright tests the HTML UI");
            if (Boolean.TRUE.equals(openapi) && Boolean.TRUE.equals(htmxHono))
                l.add("--openapi with --htmx-hono comes in a later release; for now pass --no-openapi or --no-htmx-hono");
            if (Boolean.TRUE.equals(openapi) && Boolean.TRUE.equals(honoInFront))
                l.add("--openapi with --hono-in-front comes in a later release; for now pass --no-openapi or --no-hono-in-front");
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
            if (java == null) l.add("--java 21|25");
            if (kafka == null) l.add("--kafka | --no-kafka");
            if (htmxHono == null) l.add("--htmx-hono | --no-htmx-hono");
            if (honoInFront == null && honoInFrontNeeded()) l.add("--hono-in-front | --no-hono-in-front");
            if (validation == null) l.add("--validation | --no-validation");
            if (openapi == null && openapiNeeded()) l.add("--openapi | --no-openapi");
            if (playwright == null && playwrightNeeded()) l.add("--playwright | --no-playwright");
            return l;
        }

        public Choices complete() {
            return new Choices(groupId, artifactId, pkg, java, kafka, htmxHono,
                    honoInFront != null ? honoInFront : false, validation, openapi != null ? openapi : false, playwright != null ? playwright : false);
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
        sb.append(" --java ").append(c.java != null ? c.java.toString() : "21|25");
        flag(sb, "kafka", c.kafka);
        flag(sb, "htmx-hono", c.htmxHono);
        if (c.honoInFrontNeeded()) flag(sb, "hono-in-front", c.honoInFront);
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
        p.java = java;
        p.kafka = kafka;
        p.htmxHono = htmxHono;
        p.honoInFront = honoInFront;
        p.validation = validation;
        p.openapi = openapi;
        p.playwright = playwright;
        return p;
    }
}
