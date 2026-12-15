package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Every planted case still fits its state's project, so a template change that breaks an edit shows up here and not
 * first in the build matrix. That the planted project then fails as expected is the matrix's part.
 */
class PlantedCaseTest {

    private static final Path CASES = Path.of("src/test/resources/verify-fails");

    @TempDir
    Path tmp;
    Path project;
    Path caseDir;

    @BeforeEach
    void dirs() throws IOException {
        project = Files.createDirectories(tmp.resolve("project"));
        caseDir = Files.createDirectories(tmp.resolve("some-state/some-case"));
    }

    static List<String> cases() throws IOException {
        try (Stream<Path> s = Files.find(CASES, 2, (p, a) -> a.isDirectory())) {
            return s.map(CASES::relativize).filter(p -> p.getNameCount() == 2).map(p -> p.toString().replace('\\', '/')).sorted().toList();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void fits_the_clean_project(String name) throws IOException {
        String stateName = name.substring(0, name.indexOf('/'));
        States.State state = States.all().stream().filter(s -> s.name().equals(stateName)).findFirst().orElseThrow();
        var clean = States.contents(new Renderer().render(state.model()));
        for (var e : clean.entrySet()) write(project.resolve(e.getKey()), new String(e.getValue(), StandardCharsets.UTF_8));
        var before = States.read(project);

        PlantedCase.plant(CASES.resolve(name), project);

        var after = States.read(project);
        assertThat(CASES.resolve(name).resolve("expect")).isRegularFile();
        assertThat(after.size() > before.size()
                || before.entrySet().stream().anyMatch(e -> !Arrays.equals(e.getValue(), after.get(e.getKey()))))
                .as("the case changes the project").isTrue();
    }

    @Test
    void applies_edits_and_copies_new_files() throws IOException {
        write(project.resolve("a.txt"), "one\ntwo\n\nthree\nend");
        write(caseDir.resolve("expect"), "x\n");
        write(caseDir.resolve("sub/new.txt"), "new\n");
        write(caseDir.resolve("edits"), """
                # a comment
                @@ a.txt
                 one
                -two
                -
                +2

                @@ a.txt
                 end
                +really
                """);

        PlantedCase.plant(caseDir, project);

        assertThat(project.resolve("a.txt")).hasContent("one\n2\nthree\nend\nreally");
        assertThat(States.read(project)).containsOnlyKeys("a.txt", "sub/new.txt");
    }

    @Test
    void missing_text_fails_naming_case_and_file() throws IOException {
        write(project.resolve("a.txt"), "one\n");
        fails("@@ a.txt\n-two\n+2\n", "some-state/some-case", "text not found in a.txt", "two");
    }

    @Test
    void text_found_twice_fails() throws IOException {
        write(project.resolve("a.txt"), "one\none\n");
        fails("@@ a.txt\n-one\n", "some-state/some-case", "more than once in a.txt");
    }

    @Test
    void missing_file_fails() throws IOException {
        fails("@@ gone.txt\n-one\n", "some-state/some-case", "gone.txt is not in the clean project");
    }

    @Test
    void malformed_edits_fail() throws IOException {
        write(project.resolve("a.txt"), "one\n");
        fails("-one\n", "expected \"@@ <file>\"");
        fails("@@ a.txt\none\n", "must start with");
        fails("@@ a.txt\n+one\n", "to find its place by");
        fails("@@ a.txt\n one\n", "changes nothing");
        fails("# nothing\n", "has no edit");
    }

    @Test
    void full_copy_of_a_clean_file_fails() throws IOException {
        write(project.resolve("a.txt"), "one\n");
        write(caseDir.resolve("a.txt"), "two\n");
        assertThatThrownBy(() -> PlantedCase.plant(caseDir, project))
                .isInstanceOf(PlantedCase.PlantException.class)
                .hasMessageContaining("some-state/some-case: a.txt exists in the clean project");
    }

    private void fails(String edits, String... messageParts) throws IOException {
        write(caseDir.resolve("edits"), edits);
        assertThatThrownBy(() -> PlantedCase.plant(caseDir, project))
                .isInstanceOf(PlantedCase.PlantException.class)
                .hasMessageContainingAll(messageParts);
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
