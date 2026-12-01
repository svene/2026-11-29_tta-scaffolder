package io.github.svene.ttascaffolder;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The list of template files with their executable bit, written at build time ({@link #main}) to
 * {@code templates.index}, because neither {@code target/classes} nor the jar keeps file permissions
 * and a jar cannot be listed portably. One line per file: {@code x <layer>/<path>} or {@code - <layer>/<path>}.
 */
public final class TemplateIndex {

    public static final String RESOURCE = "/templates.index";

    public record Entry(String layer, String path, boolean executable) {
        public String resource() {
            return "/templates/" + layer + "/" + path;
        }
    }

    private TemplateIndex() {
    }

    /** Build time: {@code TemplateIndex <templates dir> <index file>}. */
    public static void main(String[] args) throws IOException {
        Path root = Path.of(args[0]);
        List<String> lines = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(Files::isRegularFile).sorted().toList()) {
                String rel = root.relativize(p).toString().replace('\\', '/');
                if (!rel.contains("/")) continue; // SOURCE.md and other notes beside the layers
                lines.add((Files.isExecutable(p) ? "x " : "- ") + rel);
            }
        }
        Files.createDirectories(Path.of(args[1]).getParent());
        Files.write(Path.of(args[1]), lines, StandardCharsets.UTF_8);
    }

    /** Run time: every entry, in index order. */
    public static List<Entry> load() {
        try (InputStream in = TemplateIndex.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException(RESOURCE + " is missing from the classpath");
            List<Entry> l = new ArrayList<>();
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isBlank()) continue;
                String rel = line.substring(2);
                int slash = rel.indexOf('/');
                l.add(new Entry(rel.substring(0, slash), rel.substring(slash + 1), line.charAt(0) == 'x'));
            }
            return l;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
