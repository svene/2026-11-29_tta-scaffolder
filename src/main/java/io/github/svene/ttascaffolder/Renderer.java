package io.github.svene.ttascaffolder;

import com.samskivert.mustache.Mustache;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Renders a state's layers, in chain order, into one file tree. A later layer's file replaces an
 * earlier one at the same path. Only {@code *.mustache} files are rendered (suffix stripped); a
 * rendered file that comes out empty produces no file. Everything else is copied byte for byte.
 */
public final class Renderer {

    public record OutputFile(byte[] content, boolean executable) {
    }

    private static final String SUFFIX = ".mustache";
    private static final Mustache.Compiler COMPILER = Mustache.compiler()
            .escapeHTML(false)
            .strictSections(true);

    private final List<TemplateIndex.Entry> index;

    public Renderer() {
        this(TemplateIndex.load());
    }

    Renderer(List<TemplateIndex.Entry> index) {
        this.index = index;
    }

    /** The full tree of the state described by {@code model}, by relative output path. */
    public Map<String, OutputFile> render(Map<String, Object> model) {
        @SuppressWarnings("unchecked")
        List<String> layers = (List<String>) model.get("layers");
        Map<String, OutputFile> out = new TreeMap<>();
        for (String layer : layers) {
            for (TemplateIndex.Entry e : index) {
                if (!e.layer().equals(layer)) continue;
                boolean template = e.path().endsWith(SUFFIX);
                String path = outputPath(e.path(), model);
                if (template) path = path.substring(0, path.length() - SUFFIX.length());
                byte[] bytes = read(e.resource());
                if (template) {
                    String text = COMPILER.compile(new String(bytes, StandardCharsets.UTF_8)).execute(model);
                    if (text.isEmpty()) continue;
                    bytes = text.getBytes(StandardCharsets.UTF_8);
                }
                out.put(path, new OutputFile(bytes, e.executable()));
            }
        }
        return out;
    }

    /** Folder and file names are always rendered; a {@code dot-} prefix becomes {@code .}. */
    static String outputPath(String templatePath, Map<String, Object> model) {
        StringBuilder sb = new StringBuilder();
        for (String segment : templatePath.split("/")) {
            if (!sb.isEmpty()) sb.append('/');
            sb.append(segment.startsWith("dot-") ? "." + segment.substring(4) : segment);
        }
        return COMPILER.compile(sb.toString()).execute(model);
    }

    private static byte[] read(String resource) {
        try (InputStream in = Renderer.class.getResourceAsStream(resource)) {
            if (in == null) throw new IllegalStateException("template missing from the classpath: " + resource);
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Writes a rendered tree below {@code dir}. Every path must stay inside {@code dir}.
     *
     * @throws PathGuardException if a path would land outside {@code dir}
     */
    public static void write(Path dir, Map<String, OutputFile> tree) throws IOException {
        Path root = dir.toAbsolutePath().normalize();
        for (var e : tree.entrySet()) {
            Path target = root.resolve(e.getKey()).normalize();
            if (!target.startsWith(root) || target.equals(root)) throw new PathGuardException(e.getKey(), root);
        }
        for (var e : tree.entrySet()) {
            Path target = root.resolve(e.getKey()).normalize();
            Files.createDirectories(target.getParent());
            Files.write(target, e.getValue().content());
            if (e.getValue().executable()) makeExecutable(target);
        }
    }

    private static void makeExecutable(Path p) throws IOException {
        try {
            Set<PosixFilePermission> perms = Files.getPosixFilePermissions(p);
            perms.add(PosixFilePermission.OWNER_EXECUTE);
            perms.add(PosixFilePermission.GROUP_EXECUTE);
            perms.add(PosixFilePermission.OTHERS_EXECUTE);
            Files.setPosixFilePermissions(p, perms);
        } catch (UnsupportedOperationException e) {
            p.toFile().setExecutable(true, false);
        }
    }

    public static final class PathGuardException extends RuntimeException {
        PathGuardException(String path, Path root) {
            super("rendered path " + path + " is outside " + root);
        }
    }
}
