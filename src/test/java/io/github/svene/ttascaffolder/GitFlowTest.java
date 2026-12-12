package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The commit sequence of a real run, and what a failing step leaves behind. */
class GitFlowTest {

    static final String[] ALL_YES = {"shop", "--artifact-id", "shop", "--group-id", "org.acme", "--package", "org.acme.shop",
            "--java", "21", "--kafka", "--no-avro", "--htmx-hono", "--validation", "--openapi", "--playwright"};

    @TempDir
    Path tmp;

    @Test
    void all_yes_run_commits_each_prefix_state() throws Exception {
        TestEnv env = new TestEnv(tmp);
        assertThat(env.run(ALL_YES)).as(env.err()).isEqualTo(0);

        Path dir = env.cwd.resolve("shop");
        Git git = new Git(dir, env.gitEnv);
        assertThat(git.run("log", "--reverse", "--format=%s").lines().toList()).containsExactly(
                "Bare project shop (Quarkus 3.40.1.2, Java 21)",
                "Apply triptych architecture",
                "Add Kafka (inbound-kafka, outbound-kafka)",
                "Add htmx + Hono frontend",
                "Apply validation",
                "Apply OpenAPI",
                "Add Playwright browser tests");
        assertThat(git.run("status", "--porcelain")).isEmpty();

        List<String> revs = git.run("rev-list", "--reverse", "HEAD").lines().toList();
        List<String> states = List.of("bare", "triptych", "kafka", "kafka+htmx-hono", "kafka+htmx-hono+validation",
                "kafka+htmx-hono+validation+openapi", "kafka+htmx-hono+validation+openapi+playwright");
        for (int i = 0; i < revs.size(); i++) {
            git.run("checkout", "--quiet", revs.get(i));
            Map<String, byte[]> tree = States.read(dir);
            Map<String, byte[]> golden = States.read(States.goldenDir().resolve(states.get(i)));
            assertThat(tree.keySet()).as(states.get(i)).containsExactlyElementsOf(golden.keySet());
            for (var e : golden.entrySet())
                assertThat(tree.get(e.getKey())).as(states.get(i) + "/" + e.getKey()).isEqualTo(e.getValue());
        }
        assertThat(git.run("ls-files", "-s", "mvnw")).startsWith("100755");
        assertThat(git.run("ls-files", "-s", "ttaw")).startsWith("100755");
        assertThat(env.out()).contains("Created " + dir, "Add Playwright browser tests", "./mvnw verify",
                "cd e2e-playwright && npm test", "Docker");
    }

    @Test
    void failing_step_keeps_earlier_commits_and_prints_the_reproduction_line() throws Exception {
        TestEnv env = new TestEnv(tmp);
        Renderer real = new Renderer();
        env.renderer = model -> {
            if (Boolean.TRUE.equals(model.get("htmxHono"))) {
                Path dir = env.cwd.resolve("shop");
                try {
                    Files.writeString(dir.resolve("partial.txt"), "half a step");
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                throw new IllegalStateException("injected render error");
            }
            return real.render(model);
        };
        assertThat(env.run(ALL_YES)).isEqualTo(1);

        Git git = new Git(env.cwd.resolve("shop"), env.gitEnv);
        assertThat(git.run("log", "--reverse", "--format=%s").lines().toList()).containsExactly(
                "Bare project shop (Quarkus 3.40.1.2, Java 21)",
                "Apply triptych architecture",
                "Add Kafka (inbound-kafka, outbound-kafka)");
        assertThat(git.run("status", "--porcelain")).contains("partial.txt");
        assertThat(env.err()).contains("htmx + Hono", "injected render error", "tta " + States.VERSION,
                "delete " + env.cwd.resolve("shop"),
                "tta " + env.cwd.resolve("shop") + " --artifact-id shop --group-id org.acme --package org.acme.shop"
                        + " --java 21 --kafka --no-avro --htmx-hono --validation --openapi --playwright");
    }

    @Test
    void missing_git_identity_exits_1_before_writing() throws Exception {
        TestEnv env = new TestEnv(tmp);
        Path empty = tmp.resolve("empty-gitconfig");
        Files.writeString(empty, "", StandardCharsets.UTF_8);
        Main.Env e = new Main.Env(new java.io.BufferedReader(new java.io.StringReader("")),
                new java.io.PrintStream(env.out, true), new java.io.PrintStream(env.err, true), false, env.cwd,
                Map.of("GIT_CONFIG_GLOBAL", empty.toString(), "GIT_CONFIG_NOSYSTEM", "1",
                        "GIT_AUTHOR_NAME", "", "GIT_COMMITTER_NAME", "", "EMAIL", ""),
                m -> new Renderer().render(m), States.VERSION, 25);
        // user.name read through git config only, so the empty global config is enough
        assertThat(Main.run(ALL_YES, e)).isEqualTo(1);
        assertThat(env.err()).contains("user.name");
        assertThat(env.cwd.resolve("shop")).doesNotExist();
    }
}
