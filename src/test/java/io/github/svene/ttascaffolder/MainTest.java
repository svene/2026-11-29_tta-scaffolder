package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The CLI around generation: flags, exit codes, --choices, the confirm screen. */
class MainTest {

    @TempDir
    Path tmp;

    @Test
    void missing_choices_without_a_terminal_exit_2_and_list_the_flags() {
        TestEnv env = new TestEnv(tmp);
        assertThat(env.run("shop", "--kafka", "--no-htmx-hono")).isEqualTo(2);
        assertThat(env.err()).contains("missing choices", "  --group-id <group-id>",
                "  --avro | --no-avro", "  --hono-in-front | --no-hono-in-front", "  --validation | --no-validation",
                "--kafka --[no-]avro --no-htmx-hono --[no-]hono-in-front --[no-]hono-behind --[no-]jablona --[no-]validation")
                .doesNotContain("--kafka | --no-kafka", "  --htmx-hono | --no-htmx-hono");
        assertThat(env.cwd.resolve("shop")).doesNotExist();
    }

    @Test
    void avro_without_kafka_exits_2() {
        TestEnv env = new TestEnv(tmp);
        assertThat(env.run("shop", "--avro", "--no-kafka")).isEqualTo(2);
        assertThat(env.err()).contains("--avro needs --kafka");
        assertThat(env.cwd.resolve("shop")).doesNotExist();
    }

    @Test
    void non_interactive_flag_wins_over_a_terminal() {
        TestEnv env = new TestEnv(tmp);
        env.terminal = true;
        assertThat(env.run("shop", "--non-interactive")).isEqualTo(2);
        assertThat(env.out()).doesNotContain("Artifact ID");
    }

    @Test
    void usage_errors_exit_2() {
        TestEnv env = new TestEnv(tmp);
        assertThat(env.run("--bogus")).isEqualTo(2);
        assertThat(env.run("--java", "25")).isEqualTo(2);
        assertThat(env.run("--no-htmx-hono", "--no-hono-in-front", "--no-hono-behind", "--playwright")).isEqualTo(2);
        assertThat(env.run("--htmx-hono", "--hono-in-front")).isEqualTo(2);
        assertThat(env.run("--hono-in-front", "--hono-behind")).isEqualTo(2);
        assertThat(env.run("--hono-behind", "--jablona")).isEqualTo(2);
        assertThat(env.run("--jablona", "--openapi")).isEqualTo(2);
        assertThat(env.run("--jablona", "--playwright")).isEqualTo(2);
        assertThat(env.run("--group-id", "a/b")).isEqualTo(2);
        assertThat(env.err()).contains("tta: --playwright needs --htmx-hono, --hono-in-front or --hono-behind",
                "tta: --htmx-hono and --hono-in-front are HTML UIs that exclude each other",
                "tta: --hono-in-front and --hono-behind are HTML UIs that exclude each other",
                "tta: --hono-behind and --jablona are HTML UIs that exclude each other",
                "tta: --openapi does not go with --jablona yet", "tta: --playwright does not go with --jablona yet",
                "tta: --group-id");
    }

    @Test
    void non_empty_target_exits_2() throws Exception {
        TestEnv env = new TestEnv(tmp);
        Files.createDirectories(env.cwd.resolve("shop"));
        Files.writeString(env.cwd.resolve("shop/x"), "");
        assertThat(env.run(GitFlowTest.ALL_YES)).isEqualTo(2);
        assertThat(env.err()).contains("not empty");
    }

    @Test
    void choices_file_loads_and_flags_override() throws Exception {
        TestEnv env = new TestEnv(tmp);
        Files.writeString(env.cwd.resolve("c.properties"), """
                scaffolder-version=9.9.9
                group-id=org.acme
                artifact-id=shop
                package=org.acme.shop
                kafka=true
                htmx-hono=false
                validation=true
                playwright=false
                """);
        assertThat(env.run("p", "--choices", "c.properties", "--no-kafka")).as(env.err()).isEqualTo(0);
        assertThat(env.err()).contains("warning", "9.9.9");
        assertThat(Files.readString(env.cwd.resolve("p/.tta-scaffolder.properties")))
                .contains("kafka=false", "hono-behind=false", "jablona=false", "validation=true", "scaffolder-version=0.0.0");
    }

    @Test
    void choices_file_errors_exit_2_and_name_the_key() throws Exception {
        TestEnv env = new TestEnv(tmp);
        Files.writeString(env.cwd.resolve("u.properties"), "colour=blue\n");
        Files.writeString(env.cwd.resolve("v.properties"), "kafka=yes\n");
        Files.writeString(env.cwd.resolve("m.properties"), "group-id=org.acme\n");
        assertThat(env.run("p", "--choices", "u.properties")).isEqualTo(2);
        assertThat(env.run("p", "--choices", "v.properties")).isEqualTo(2);
        assertThat(env.run("p", "--choices", "m.properties")).isEqualTo(2);
        assertThat(env.run("p", "--choices", "nope.properties")).isEqualTo(2);
        assertThat(env.err()).contains("unknown key colour", "invalid value for kafka", "--artifact-id <artifact-id>",
                "not found");
    }

    @Test
    void interactive_run_asks_shows_the_confirm_screen_and_n_writes_nothing() {
        TestEnv env = new TestEnv(tmp);
        env.terminal = true;
        env.stdin = "\norg.acme\n\ny\nn\nn\nn\nn\nn\nn\nn\nn\n";
        assertThat(env.run("shop", "--verify")).isEqualTo(1);
        Path dir = env.cwd.resolve("shop");
        assertThat(env.out()).contains(
                "New TTA project in " + dir + "\n\nArtifact ID [shop]: ",
                "New project org.acme:shop, package org.acme.shop, Java 25, in " + dir + "\n"
                        + "  1. Bare project           commit: Bare project shop (Quarkus 3.40.2.1, Java 25)\n"
                        + "  2. Triptych               commit: Apply triptych architecture\n"
                        + "  3. Kafka                  commit: Add Kafka (inbound-kafka, outbound-kafka)\n"
                        + "Each step gets its own commit. ./mvnw verify runs once at the end.\n"
                        + "Same run, non-interactive:\n"
                        + "  tta " + dir + " --artifact-id shop --group-id org.acme --package org.acme.shop"
                        + " --kafka --no-avro --no-htmx-hono --no-hono-in-front --no-hono-behind --no-jablona --no-validation --no-openapi --verify\n"
                        + "Create this project? (y/n) Nothing written.");
        assertThat(dir).doesNotExist();
    }

    @Test
    void interactive_run_with_yes_skips_the_confirm_screen() {
        TestEnv env = new TestEnv(tmp);
        env.terminal = true;
        env.stdin = "n\nn\n";
        assertThat(env.run("shop", "--artifact-id", "shop", "--group-id", "org.acme", "--package", "org.acme.shop",
                "--no-kafka", "--no-htmx-hono", "--no-hono-in-front", "--no-hono-behind", "--no-jablona", "--yes")).as(env.err()).isEqualTo(0);
        assertThat(env.out()).contains("Input validation").doesNotContain("Artifact ID", "Create this project");
    }

    @Test
    void end_of_input_exits_2() {
        TestEnv env = new TestEnv(tmp);
        env.terminal = true;
        env.stdin = "shop\n";
        assertThat(env.run("shop")).isEqualTo(2);
        assertThat(env.cwd.resolve("shop")).doesNotExist();
    }

    @Test
    void an_older_choices_file_with_java_25_is_replayed_and_the_key_ignored() throws Exception {
        TestEnv env = new TestEnv(tmp);
        olderChoicesFile(env, "25");
        assertThat(env.run("p", "--choices", "c.properties")).as(env.err()).isEqualTo(0);
        assertThat(Files.readString(env.cwd.resolve("p/.tta-scaffolder.properties"))).doesNotContain("java=");
    }

    @Test
    void an_older_choices_file_with_java_21_stops_and_names_the_last_version_that_supports_it() throws Exception {
        TestEnv env = new TestEnv(tmp);
        olderChoicesFile(env, "21");
        assertThat(env.run("p", "--choices", "c.properties")).isEqualTo(2);
        assertThat(env.run("diff", "--add", "kafka", "--choices", "c.properties")).isEqualTo(2);
        assertThat(env.err().lines().filter(l -> l.contains("java=21") && l.contains("this version needs Java 25"))).hasSize(2);
        assertThat(env.err().lines().filter(l -> l.contains("tta 0.18.0 is the last version that supports Java 21"))).hasSize(2);
        assertThat(env.cwd.resolve("p")).doesNotExist();
    }

    @Test
    void an_older_choices_file_with_another_java_exits_2() throws Exception {
        TestEnv env = new TestEnv(tmp);
        olderChoicesFile(env, "17");
        assertThat(env.run("p", "--choices", "c.properties")).isEqualTo(2);
        assertThat(env.err()).contains("invalid value for java");
    }

    private static void olderChoicesFile(TestEnv env, String java) throws Exception {
        Files.writeString(env.cwd.resolve("c.properties"), """
                scaffolder-version=0.18.0
                group-id=org.acme
                artifact-id=shop
                package=org.acme.shop
                java=%s
                kafka=false
                avro=false
                htmx-hono=false
                hono-in-front=false
                validation=false
                openapi=false
                playwright=false
                """.formatted(java));
    }

    @Test
    void path_guard_rejects_paths_outside_the_target() {
        Path dir = tmp.resolve("t");
        var tree = java.util.Map.of("../escape.txt", new Renderer.OutputFile(new byte[0], false));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> Renderer.write(dir, tree))
                .isInstanceOf(Renderer.PathGuardException.class);
        assertThat(tmp.resolve("escape.txt")).doesNotExist();
    }
}
