package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Keeps the CI matrix in {@code ci.yml} valid: its two jobs together run the states that no {@code +playwright} twin
 * covers, {@code matrix} (PRs and tags) holds the PR set and {@code matrix-rest} (tags only) the others, and a part
 * list is complete. A state is left out if its twin exists and it has no planted cases, since Playwright only adds files.
 */
class MatrixStatesTest {

    private static final Path CI = Path.of(".github/workflows/ci.yml");
    private static final Path VERIFY_FAILS = Path.of("src/test/resources/verify-fails");
    private static final Pattern PART = Pattern.compile("(.+)\\.(\\d+)of(\\d+)");
    private static final String PLAYWRIGHT_FILE = "app-server/src/test/java/org/acme/shop/devsupport/PlaywrightConventionsTest.java";

    @Test
    void ci_runs_the_states_that_a_twin_does_not_cover() throws IOException {
        Set<String> expected = new TreeSet<>();
        for (States.State s : States.all()) {
            if (!leftOut(s.name())) expected.add(s.name());
        }
        Set<String> prSet = baseStates("matrix");
        Set<String> rest = baseStates("matrix-rest");
        assertThat(prSet).as("states in both matrix and matrix-rest of ci.yml").doesNotContainAnyElementsOf(rest);
        Set<String> inCi = new TreeSet<>(prSet);
        inCi.addAll(rest);
        assertThat(inCi).as("base states in ci.yml: States.all() less the states a +playwright twin covers"
                + " (a left-out state with a planted case belongs in ci.yml)").isEqualTo(expected);
    }

    @Test
    void prs_run_the_states_with_planted_cases_and_those_with_the_most_options() throws IOException {
        Set<String> expected = new TreeSet<>();
        for (States.State s : States.all()) {
            boolean covered = States.all().stream().anyMatch(o -> !o.name().equals(s.name())
                    && options(o).size() > options(s).size() && options(o).containsAll(options(s)));
            if (hasPlantedCases(s.name()) || !covered) expected.add(s.name());
        }
        assertThat(baseStates("matrix")).as("base states of the job matrix in ci.yml, the PR set: the states with"
                + " planted cases, and those that no other state has all options of and more").isEqualTo(expected);
    }

    @Test
    void ci_lists_each_state_once_or_in_all_its_parts() throws IOException {
        List<String> entries = new ArrayList<>(ciEntries("matrix"));
        entries.addAll(ciEntries("matrix-rest"));
        assertThat(entries).as("entries of ci.yml").doesNotHaveDuplicates();
        Map<String, List<int[]>> parts = new TreeMap<>();
        List<String> whole = new ArrayList<>();
        for (String entry : entries) {
            Matcher m = PART.matcher(entry);
            if (m.matches()) {
                parts.computeIfAbsent(m.group(1), k -> new ArrayList<>())
                        .add(new int[] {Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))});
            } else {
                whole.add(entry);
            }
        }
        for (String state : parts.keySet()) {
            assertThat(whole).as(state + " is listed whole and in parts").doesNotContain(state);
            List<int[]> ps = parts.get(state);
            int total = ps.get(0)[1];
            assertThat(ps).as("parts of " + state + " name one M").allSatisfy(p -> assertThat(p[1]).isEqualTo(total));
            assertThat(ps.stream().map(p -> p[0]).collect(Collectors.toSet()))
                    .as("parts of " + state + ", 1of" + total + " to " + total + "of" + total)
                    .isEqualTo(java.util.stream.IntStream.rangeClosed(1, total).boxed().collect(Collectors.toSet()));
        }
    }

    static List<States.State> twinned() {
        Set<String> names = new HashSet<>();
        States.all().forEach(s -> names.add(s.name()));
        return States.all().stream().filter(s -> names.contains(s.name() + "+playwright")).toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("twinned")
    void playwright_only_adds(States.State state) {
        States.State twin = States.all().stream().filter(s -> s.name().equals(state.name() + "+playwright")).findFirst().orElseThrow();
        Map<String, byte[]> plain = States.contents(new Renderer().render(state.model()));
        Map<String, byte[]> with = States.contents(new Renderer().render(twin.model()));
        String why = "the states that CI leaves out are no longer covered by their +playwright twins: ";
        assertThat(with.keySet()).as(why + twin.name() + " lacks files of " + state.name()).containsAll(plain.keySet());
        Set<String> changed = new TreeSet<>();
        plain.forEach((k, v) -> {
            if (!Arrays.equals(v, with.get(k))) changed.add(k);
        });
        assertThat(changed).as(why + "files of " + state.name() + " that " + twin.name() + " changes")
                .isSubsetOf("README.md", ".tta-scaffolder.properties");
        Set<String> added = new TreeSet<>(with.keySet());
        added.removeAll(plain.keySet());
        assertThat(added).as(why + "files that " + twin.name() + " adds")
                .allSatisfy(f -> assertThat(f.startsWith("e2e-playwright/") || f.equals(PLAYWRIGHT_FILE)).isTrue());
    }

    /** The rule: the state has a +playwright twin and no folder in verify-fails. */
    private static boolean leftOut(String state) {
        boolean twin = States.all().stream().anyMatch(s -> s.name().equals(state + "+playwright"));
        return twin && !hasPlantedCases(state);
    }

    private static boolean hasPlantedCases(String state) {
        return Files.isDirectory(VERIFY_FAILS.resolve(state));
    }

    /** The Technologies and Techniques in the state's name; none for {@code bare} and {@code triptych}. */
    private static Set<String> options(States.State state) {
        return Set.of("bare", "triptych").contains(state.name()) ? Set.of() : Set.of(state.name().split("\\+"));
    }

    /** The states of a job in ci.yml, parts as their state. */
    private static Set<String> baseStates(String job) throws IOException {
        Set<String> states = new TreeSet<>();
        for (String entry : ciEntries(job)) {
            Matcher m = PART.matcher(entry);
            states.add(m.matches() ? m.group(1) : entry);
        }
        return states;
    }

    /** The {@code - …} lines under {@code state:} of the job in ci.yml. */
    private static List<String> ciEntries(String job) throws IOException {
        List<String> lines = Files.readAllLines(CI);
        int start = lines.indexOf("  " + job + ":");
        assertThat(start).as("a job '" + job + "' in ci.yml").isNotNegative();
        int i = start + 1;
        while (i < lines.size() && !lines.get(i).trim().equals("state:") && !lines.get(i).matches("  \\S.*")) i++;
        assertThat(i < lines.size() && lines.get(i).trim().equals("state:")).as("a 'state:' line in job " + job + " of ci.yml").isTrue();
        List<String> entries = new ArrayList<>();
        for (i++; i < lines.size() && lines.get(i).trim().startsWith("- "); i++) {
            entries.add(lines.get(i).trim().substring(2).trim());
        }
        assertThat(entries).as("entries under state: of job " + job + " in ci.yml").isNotEmpty();
        return entries;
    }
}
