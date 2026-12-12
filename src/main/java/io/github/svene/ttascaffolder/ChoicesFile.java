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
            "java", "kafka", "avro", "htmx-hono", "hono-in-front", "validation", "openapi", "playwright");

    /** An unknown key or an invalid value; names the key. */
    public static final class InvalidException extends Exception {
        InvalidException(String message) {
            super(message);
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
            if (!KEYS.contains(k)) throw new InvalidException("unknown key " + k + " in " + file);
        }
        Choices.Partial c = new Choices.Partial();
        c.groupId = id(p, "group-id", file);
        c.artifactId = id(p, "artifact-id", file);
        c.pkg = p.getProperty("package");
        if (c.pkg != null && Choices.validPackage(c.pkg) != null) throw invalid("package", c.pkg, file);
        String java = p.getProperty("java");
        if (java != null) {
            try {
                c.java = Integer.parseInt(java.trim());
            } catch (NumberFormatException e) {
                throw invalid("java", java, file);
            }
            if (Choices.validJava(c.java) != null) throw invalid("java", java, file);
        }
        c.kafka = bool(p, "kafka", file);
        c.avro = bool(p, "avro", file);
        c.htmxHono = bool(p, "htmx-hono", file);
        c.honoInFront = bool(p, "hono-in-front", file);
        c.validation = bool(p, "validation", file);
        c.openapi = bool(p, "openapi", file);
        c.playwright = bool(p, "playwright", file);
        String version = p.getProperty("scaffolder-version");
        // A file the Scaffolder wrote before 0.10 has no openapi key: OpenAPI did not exist then.
        if (c.openapi == null && version != null) c.openapi = false;
        // A file the Scaffolder wrote before 0.12 has no hono-in-front key: Hono in front did not exist then.
        if (c.honoInFront == null && version != null) c.honoInFront = false;
        // A file the Scaffolder wrote before 0.17 has no avro key: Avro did not exist then.
        if (c.avro == null && version != null) c.avro = false;
        return new Loaded(c, version);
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
