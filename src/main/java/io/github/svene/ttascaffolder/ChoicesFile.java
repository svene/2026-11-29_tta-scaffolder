package io.github.svene.ttascaffolder;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

/** Reads a {@code .tta-scaffolder.properties} file for {@code --choices}. */
public final class ChoicesFile {

    public static final List<String> KEYS = List.of("scaffolder-version", "group-id", "artifact-id", "package",
            "kafka", "avro", "ui", "validation", "openapi", "playwright");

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
        checkJava(p.getProperty(JAVA), file);
        checkRemovedUiKeys(p, file);
        for (String k : p.stringPropertyNames()) {
            if (!KEYS.contains(k) && !k.equals(JAVA)) throw new InvalidException("unknown key " + k + " in " + file);
        }
        Choices.Partial c = new Choices.Partial();
        c.groupId = id(p, "group-id", file);
        c.artifactId = id(p, "artifact-id", file);
        c.pkg = p.getProperty("package");
        if (c.pkg != null && Choices.validPackage(c.pkg) != null) throw invalid("package", c.pkg, file);
        c.kafka = bool(p, "kafka", file);
        c.avro = bool(p, "avro", file);
        c.ui = ui(p, file);
        c.validation = bool(p, "validation", file);
        c.openapi = bool(p, "openapi", file);
        c.playwright = bool(p, "playwright", file);
        return new Loaded(c, p.getProperty("scaffolder-version"));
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

    /** Before 2.0 each HTML UI had a key of its own, true or false. Such a file is not read; the error says what to write instead. */
    private static void checkRemovedUiKeys(Properties p, Path file) throws InvalidException {
        List<Ui> removed = Ui.real().stream().filter(u -> p.getProperty(u.value) != null).toList();
        if (removed.isEmpty()) return;
        List<Ui> chosen = removed.stream().filter(u -> p.getProperty(u.value).trim().equals("true")).toList();
        String keys = removed.stream().map(u -> u.value).collect(Collectors.joining(", "));
        String instead = chosen.size() > 1 ? "<" + Ui.values("|") + ">" : chosen.isEmpty() ? Ui.NONE.value : chosen.getFirst().value;
        throw new InvalidException("old key" + (removed.size() > 1 ? "s " : " ") + keys + " in " + file + ": the HTML UI is one key now, ui",
                "Write ui=" + instead + " instead.");
    }

    private static Ui ui(Properties p, Path file) throws InvalidException {
        String v = p.getProperty("ui");
        if (v == null) return null;
        return Ui.of(v.trim()).orElseThrow(() -> new InvalidException("invalid value for ui in " + file + ": " + v,
                "The values are " + Ui.values(", ") + "."));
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
