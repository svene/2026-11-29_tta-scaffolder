package io.github.svene.ttascaffolder;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** Reads a {@code .tta-scaffolder.properties} file for {@code --choices}. */
public final class ChoicesFile {

    public static final List<String> KEYS = List.of("scaffolder-version", "group-id", "artifact-id", "package",
            "kafka", "avro", "htmx-hono", "hono-in-front", "hono-behind", "jablona", "validation", "openapi", "playwright");

    /** Files written up to 0.18 have a {@code java} key, from when the Java version was a Choice. */
    private static final String JAVA = "java";

    /** An unknown key or an invalid value; names the key. {@code hint} says what to do about it. */
    public static final class InvalidException extends Exception {
        public final String hint;

        InvalidException(String message) {
            this(message, "Fix or remove that line; the keys are " + String.join(", ", KEYS) + ".");
        }

        InvalidException(String message, String hint) {
            super(message);
            this.hint = hint;
        }
    }

    public record Loaded(Choices.Partial choices, String scaffolderVersion) {
    }

    private ChoicesFile() {
    }

    public static Loaded load(Path file) throws IOException, InvalidException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file)) {
            p.load(r);
        }
        for (String k : p.stringPropertyNames()) {
            if (!KEYS.contains(k) && !k.equals(JAVA)) throw new InvalidException("unknown key " + k + " in " + file);
        }
        checkJava(p.getProperty(JAVA), file);
        Choices.Partial c = new Choices.Partial();
        c.groupId = id(p, "group-id", file);
        c.artifactId = id(p, "artifact-id", file);
        c.pkg = p.getProperty("package");
        if (c.pkg != null && Choices.validPackage(c.pkg) != null) throw invalid("package", c.pkg, file);
        c.kafka = bool(p, "kafka", file);
        c.avro = bool(p, "avro", file);
        c.htmxHono = bool(p, "htmx-hono", file);
        c.honoInFront = bool(p, "hono-in-front", file);
        c.honoBehind = bool(p, "hono-behind", file);
        c.jablona = bool(p, "jablona", file);
        c.validation = bool(p, "validation", file);
        c.openapi = bool(p, "openapi", file);
        c.playwright = bool(p, "playwright", file);
        String version = p.getProperty("scaffolder-version");
        // A file the Scaffolder wrote before 0.10 has no openapi key: OpenAPI did not exist then.
        if (c.openapi == null && version != null) c.openapi = false;
        // A file the Scaffolder wrote before 0.12 has no hono-in-front key: Hono in front did not exist then.
        if (c.honoInFront == null && version != null) c.honoInFront = false;
        // A file the Scaffolder wrote before 1.16 has no hono-behind key: Hono behind did not exist then.
        if (c.honoBehind == null && version != null) c.honoBehind = false;
        // A file the Scaffolder wrote before 1.17 has no jablona key: Jablona did not exist then.
        if (c.jablona == null && version != null) c.jablona = false;
        // A file the Scaffolder wrote before 0.17 has no avro key: Avro did not exist then.
        if (c.avro == null && version != null) c.avro = false;
        return new Loaded(c, version);
    }

    /** The version every project has is accepted and ignored; 21 was the other answer. */
    private static void checkJava(String java, Path file) throws InvalidException {
        if (java == null || java.trim().equals(Step.JAVA_VERSION)) return;
        if (java.trim().equals("21"))
            throw new InvalidException("java=21 in " + file + ": this version needs Java " + Step.JAVA_VERSION,
                    "tta 0.18.0 is the last version that supports Java 21. Use that one, or remove the line to get a Java "
                            + Step.JAVA_VERSION + " project.");
        throw invalid(JAVA, java, file);
    }

    private static String id(Properties p, String key, Path file) throws InvalidException {
        String v = p.getProperty(key);
        if (v != null && Choices.validId(v) != null) throw invalid(key, v, file);
        return v;
    }

    private static Boolean bool(Properties p, String key, Path file) throws InvalidException {
        String v = p.getProperty(key);
        if (v == null) return null;
        return switch (v.trim()) {
            case "true" -> true;
            case "false" -> false;
            default -> throw invalid(key, v, file);
        };
    }

    private static InvalidException invalid(String key, String value, Path file) {
        return new InvalidException("invalid value for " + key + " in " + file + ": " + value);
    }
}
