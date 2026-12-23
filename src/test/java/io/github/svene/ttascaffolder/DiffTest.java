package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** {@code tta diff}: applied to a state's golden tree, its patch gives exactly the bigger state's golden tree. */
class DiffTest {

    @TempDir
    Path tmp;

    /** Every state (but bare) with every Technique set it can add, as golden-directory names. */
    static Stream<Arguments> additions() {
        List<Arguments> l = new ArrayList<>();
        for (States.State from : States.all()) {
            if (from.name().equals("bare")) continue;
            for (States.State to : States.all()) {
                if (to.name().equals("bare") || to.name().equals(from.name())) continue;
                Choices f = from.choices(), t = to.choices();
                if ((f.kafka() && !t.kafka()) || (f.avro() && !t.avro()) || (f.ui() != Ui.NONE && f.ui() != t.ui())
                        || (f.validation() && !t.validation())
                        || (f.openapi() && !t.openapi()) || (f.playwright() && !t.playwright())) continue;
                List<String> add = new ArrayList<>();
                if (t.kafka() && !f.kafka()) add.add("kafka");
                if (t.avro() && !f.avro()) add.add("avro");
                if (t.ui() != f.ui()) add.add(t.ui().value);
                if (t.validation() && !f.validation()) add.add("validation");
                if (t.openapi() && !f.openapi()) add.add("openapi");
                if (t.playwright() && !f.playwright()) add.add("playwright");
                l.add(Arguments.of(from.name(), String.join(",", add), to.name()));
            }
        }
        return l.stream();
    }

    @ParameterizedTest(name = "{0} --add {1} = {2}")
    @MethodSource("additions")
    void patch_turns_one_golden_state_into_the_other(String from, String add, String to) throws Exception {
        TestEnv env = new TestEnv(tmp);
        Path project = copyGolden(from, env.cwd.resolve("shop"));
        Path target = tmp.resolve("target-render");

        int exit = env.run("diff", "--add", add, "--choices", "shop/.tta-scaffolder.properties", "--target", target.toString());
        assertThat(exit).as(env.err()).isEqualTo(0);
        assertThat(env.err()).isEmpty();
        String patch = env.out();
        assertThat(patch).startsWith("diff --git a/").contains("+++ b/.tta-scaffolder.properties");

        Path patchFile = tmp.resolve("add.patch");
        Files.writeString(patchFile, patch);
        Git git = new Git(project, env.gitEnv);
        git.run("init", "--quiet");
        git.run("apply", "--whitespace=nowarn", patchFile.toString());

        assertSameTree(project, States.goldenDir().resolve(to), to);
        assertSameTree(target, States.goldenDir().resolve(to), to + " (--target)");
    }

    @Test
    void patch_is_empty_of_noise_and_never_touches_the_project() throws Exception {
        TestEnv env = new TestEnv(tmp);
        Path project = copyGolden("triptych", env.cwd);
        Map<String, byte[]> before = States.read(project);
        assertThat(env.run("diff", "--add", "validation")).as(env.err()).isEqualTo(0);
        assertThat(env.out()).contains("diff --git a/.tta-scaffolder.properties b/.tta-scaffolder.properties",
                "-validation=false", "+validation=true");
        Map<String, byte[]> after = States.read(project);
        assertThat(after.keySet()).isEqualTo(before.keySet());
        for (var e : before.entrySet()) assertThat(after.get(e.getKey())).isEqualTo(e.getValue());
    }

    @Test
    void usage_errors_exit_2() throws Exception {
        TestEnv env = new TestEnv(tmp);
        assertThat(env.run("diff", "--add", "kafka")).isEqualTo(2);
        assertThat(env.err()).contains("choices file not found");

        copyGolden("kafka", env.cwd);
        assertThat(new TestEnv(tmp.resolve("a")).run("diff")).isEqualTo(2);
        for (String[] args : List.of(new String[]{"diff", "--add", "postgres"}, new String[]{"diff", "--add", "kafka"},
                new String[]{"diff", "--add", "playwright"}, new String[]{"diff", "--add", "htmx-hono,hono-in-front"},
                new String[]{"diff", "--add", "hono-in-front,hono-behind"},
                new String[]{"diff", "--add", "hono-behind,jablona"}, new String[]{"diff", "--add", "jablona,openapi"},
                new String[]{"diff", "--add", "jablona,playwright"})) {
            TestEnv e = new TestEnv(tmp.resolve("e" + args[2]));
            copyGolden("kafka", e.cwd);
            assertThat(e.run(args)).as(String.join(" ", args)).isEqualTo(2);
            assertThat(e.out()).isEmpty();
        }
    }

    @Test
    void avro_needs_kafka_present_or_added() throws Exception {
        TestEnv env = new TestEnv(tmp);
        copyGolden("triptych", env.cwd);
        assertThat(env.run("diff", "--add", "avro")).isEqualTo(2);
        assertThat(env.err()).contains("avro needs kafka", "--add kafka,avro");
        assertThat(env.out()).isEmpty();
    }

    @Test
    void a_second_html_ui_is_an_error() throws Exception {
        TestEnv env = new TestEnv(tmp);
        copyGolden("hono-behind", env.cwd);
        assertThat(env.run("diff", "--add", "jablona")).isEqualTo(2);
        assertThat(env.run("diff", "--add", "hono-behind")).isEqualTo(2);
        assertThat(env.err()).contains("hono-behind and jablona are HTML UIs that exclude each other", "hono-behind is already in");
        assertThat(env.out()).isEmpty();
    }

    @Test
    void a_choices_file_with_the_old_keys_or_without_a_key_exits_2() throws Exception {
        TestEnv env = new TestEnv(tmp);
        copyGolden("triptych", env.cwd);
        Path props = env.cwd.resolve(".tta-scaffolder.properties");
        String now = Files.readString(props);
        Files.writeString(props, now.replace("ui=none", "htmx-hono=false\nhono-in-front=true"));
        assertThat(env.run("diff", "--add", "kafka")).isEqualTo(2);
        Files.writeString(props, now.replace("ui=none\n", ""));
        assertThat(env.run("diff", "--add", "kafka")).isEqualTo(2);
        assertThat(env.err()).contains("old keys htmx-hono, hono-in-front", "Write ui=hono-in-front instead.", "lacks ui");
        assertThat(env.out()).isEmpty();
    }

    @Test
    void target_must_be_empty() throws Exception {
        TestEnv env = new TestEnv(tmp);
        copyGolden("triptych", env.cwd);
        Files.writeString(Files.createDirectories(tmp.resolve("t")).resolve("x"), "x");
        assertThat(env.run("diff", "--add", "kafka", "--target", tmp.resolve("t").toString())).isEqualTo(2);
        assertThat(env.out()).isEmpty();
    }

    @Test
    void another_tta_version_warns_on_stderr_only() throws Exception {
        TestEnv env = new TestEnv(tmp);
        copyGolden("triptych", env.cwd);
        Path props = env.cwd.resolve(".tta-scaffolder.properties");
        Files.writeString(props, Files.readString(props).replace("scaffolder-version=0.0.0", "scaffolder-version=0.5.0"));
        assertThat(env.run("diff", "--add", "kafka")).isEqualTo(0);
        assertThat(env.err()).contains("written by tta 0.5.0");
        assertThat(env.out()).startsWith("diff --git ");
    }

    private static Path copyGolden(String state, Path dir) throws IOException {
        Path src = States.goldenDir().resolve(state);
        for (var e : States.read(src).entrySet()) {
            Path p = dir.resolve(e.getKey());
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        return dir;
    }

    private static void assertSameTree(Path actual, Path golden, String what) {
        Map<String, byte[]> a = States.read(actual), g = States.read(golden);
        assertThat(a.keySet()).as(what).containsExactlyElementsOf(g.keySet());
        for (var e : g.entrySet()) assertThat(a.get(e.getKey())).as(what + ": " + e.getKey()).isEqualTo(e.getValue());
    }
}
