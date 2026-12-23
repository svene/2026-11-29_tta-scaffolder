package io.github.svene.ttascaffolder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/** The 69 states for {@code org.acme:shop}, and helpers to compare trees with their golden copies. */
final class States {

    static final String VERSION = "0.0.0";

    /** A state: the Choices of a run, cut off after {@code upTo}. */
    record State(String name, Choices choices, Step upTo) {
        Map<String, Object> model() {
            return Model.model(choices, upTo, VERSION);
        }
    }

    private States() {
    }

    static Choices shop(boolean kafka, Ui ui, boolean validation, boolean openapi, boolean playwright) {
        return shop(kafka, false, ui, validation, openapi, playwright);
    }

    static Choices shop(boolean kafka, boolean avro, Ui ui, boolean validation, boolean openapi, boolean playwright) {
        return new Choices("org.acme", "shop", "org.acme.shop", kafka, avro, ui, validation, openapi, playwright);
    }

    static Choices allYes() {
        return shop(true, Ui.HTMX_HONO, true, false, true);
    }

    /** The name of the state after the last step of {@code layers}: its Techniques joined by {@code +}. */
    static String name(List<Step> layers) {
        if (!layers.contains(Step.TRIPTYCH)) return "bare";
        List<String> techniques = layers.stream().filter(s -> s.ordinal() > Step.TRIPTYCH.ordinal()).map(s -> s.layer).toList();
        return techniques.isEmpty() ? "triptych" : String.join("+", techniques);
    }

    static List<State> all() {
        List<State> l = new ArrayList<>();
        l.add(new State("bare", shop(false, Ui.NONE, false, false, false), Step.BARE));
        for (Ui ui : Ui.values()) {
            for (int bits = 0; bits < 32; bits++) {
                boolean k = (bits & 1) != 0, v = (bits & 2) != 0, o = (bits & 4) != 0, p = (bits & 8) != 0, a = (bits & 16) != 0;
                if (p && !ui.goesWithPlaywright()) continue;
                if (o && !ui.goesWithOpenapi()) continue;
                // Avro touches Kafka, validation and, by its test profiles, OpenAPI's test order; not the UIs or Playwright.
                if (a && (!k || ui != Ui.NONE)) continue;
                Choices c = shop(k, a, ui, v, o, p);
                l.add(new State(name(Step.chosen(c)), c, Step.PLAYWRIGHT));
            }
        }
        return l;
    }

    static Path goldenDir() {
        return Path.of(System.getProperty("golden.dir", "src/test/resources/golden"));
    }

    static boolean updating() {
        return Boolean.getBoolean("golden.update");
    }

    /** Every regular file below {@code dir} (except {@code .git}), by relative path with {@code /}. */
    static Map<String, byte[]> read(Path dir) {
        Map<String, byte[]> m = new TreeMap<>();
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                String rel = dir.relativize(p).toString().replace('\\', '/');
                if (rel.equals(".git") || rel.startsWith(".git/")) continue;
                m.put(rel, Files.readAllBytes(p));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return m;
    }

    static Map<String, byte[]> contents(Map<String, Renderer.OutputFile> tree) {
        Map<String, byte[]> m = new LinkedHashMap<>();
        tree.forEach((k, v) -> m.put(k, v.content()));
        return m;
    }
}
