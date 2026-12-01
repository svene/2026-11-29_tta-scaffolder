package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Each state's rendered tree equals its committed golden tree, file by file ({@code -Dgolden.update=true} rewrites them). */
class GoldenTreeTest {

    static Stream<States.State> states() {
        return States.all().stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("states")
    void rendered_tree_equals_golden(States.State state) throws IOException {
        Map<String, byte[]> rendered = States.contents(new Renderer().render(state.model()));
        Path golden = States.goldenDir().resolve(state.name());
        if (States.updating()) {
            rewrite(golden, rendered);
            return;
        }
        assertThat(golden).as("golden tree missing; run with -Dgolden.update=true").isDirectory();
        Map<String, byte[]> expected = States.read(golden);
        assertThat(rendered.keySet()).as("files of " + state.name()).containsExactlyElementsOf(expected.keySet());
        for (var e : expected.entrySet()) {
            assertThat(new String(rendered.get(e.getKey()), StandardCharsets.UTF_8))
                    .as(state.name() + "/" + e.getKey())
                    .isEqualTo(new String(e.getValue(), StandardCharsets.UTF_8));
            assertThat(rendered.get(e.getKey())).as(state.name() + "/" + e.getKey() + " bytes").isEqualTo(e.getValue());
        }
    }

    private static void rewrite(Path dir, Map<String, byte[]> tree) throws IOException {
        if (Files.exists(dir)) {
            try (Stream<Path> s = Files.walk(dir)) {
                for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        for (var e : tree.entrySet()) {
            Path p = dir.resolve(e.getKey());
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
    }
}
