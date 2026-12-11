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
        assertThat(env.err()).contains("missing choices", "  --group-id <group-id>", "  --java 21|25",
                "  --hono-in-front | --no-hono-in-front", "  --validation | --no-validation",
                "--kafka --no-htmx-hono --[no-]hono-in-front --[no-]validation")
                .doesNotContain("--kafka | --no-kafka", "  --htmx-hono | --no-htmx-hono");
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
        assertThat(env.run("--java", "x")).isEqualTo(2);
        assertThat(env.run("--bogus")).isEqualTo(2);
        assertThat(env.run("--java", "17")).isEqualTo(2);
        assertThat(env.run("--no-htmx-hono", "--no-hono-in-front", "--playwright")).isEqualTo(2);
        assertThat(env.run("--htmx-hono", "--hono-in-front")).isEqualTo(2);
        assertThat(env.run("--group-id", "a/b")).isEqualTo(2);
        assertThat(env.err()).contains("tta: --playwright needs --htmx-hono or --hono-in-front",
                "tta: --htmx-hono and --hono-in-front are two HTML UIs", "tta: --group-id");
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
                java=21
                kafka=true
                htmx-hono=false
                validation=true
                playwright=false
                """);
        assertThat(env.run("p", "--choices", "c.properties", "--no-kafka")).as(env.err()).isEqualTo(0);
        assertThat(env.err()).contains("warning", "9.9.9");
        assertThat(Files.readString(env.cwd.resolve("p/.tta-scaffolder.properties")))
                .contains("kafka=false", "validation=true", "scaffolder-version=0.0.0");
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
        env.stdin = "\norg.acme\n\n21\ny\nn\nn\nn\nn\nn\n";
        assertThat(env.run("shop", "--verify")).isEqualTo(1);
        Path dir = env.cwd.resolve("shop");
        assertThat(env.out()).contains(
                "New TTA project in " + dir + "\n\nArtifact ID [shop]: ",
                "New project org.acme:shop, package org.acme.shop, Java 21, in " + dir + "\n"
                        + "  1. Bare project           commit: Bare project shop (Quarkus 3.40.1.2, Java 21)\n"
                        + "  2. Triptych               commit: Apply triptych architecture\n"
                        + "  3. Kafka                  commit: Add Kafka (inbound-kafka, outbound-kafka)\n"
                        + "Each step gets its own commit. ./mvnw verify runs once at the end.\n"
                        + "Same run, non-interactive:\n"
                        + "  tta " + dir + " --artifact-id shop --group-id org.acme --package org.acme.shop"
                        + " --java 21 --kafka --no-htmx-hono --no-hono-in-front --no-validation --no-openapi --verify\n"
                        + "Create this project? (y/n) Nothing written.");
        assertThat(dir).doesNotExist();
    }

    @Test
    void interactive_run_with_yes_skips_the_confirm_screen() {
        TestEnv env = new TestEnv(tmp);
        env.terminal = true;
        env.stdin = "n\nn\n";
        assertThat(env.run("shop", "--artifact-id", "shop", "--group-id", "org.acme", "--package", "org.acme.shop", "--java", "21",
                "--no-kafka", "--no-htmx-hono", "--no-hono-in-front", "--yes")).as(env.err()).isEqualTo(0);
        assertThat(env.out()).contains("Input validation").doesNotContain("Artifact ID", "Create this project");
    }

    @Test
    void openapi_with_htmx_hono_is_a_usage_error() {
        TestEnv env = new TestEnv(tmp);
        assertThat(env.run("shop", "--artifact-id", "shop", "--group-id", "org.acme", "--package", "org.acme.shop",
                "--java", "21", "--no-kafka", "--htmx-hono", "--no-validation", "--openapi", "--no-playwright")).isEqualTo(2);
        assertThat(env.err()).contains("later release");
        assertThat(env.cwd.resolve("shop")).doesNotExist();
    }

    @Test
    void openapi_with_hono_in_front_is_a_usage_error() {
        TestEnv env = new TestEnv(tmp);
        assertThat(env.run("shop", "--artifact-id", "shop", "--group-id", "org.acme", "--package", "org.acme.shop",
                "--java", "21", "--no-kafka", "--no-htmx-hono", "--hono-in-front", "--no-validation", "--openapi",
                "--no-playwright")).isEqualTo(2);
        assertThat(env.err()).contains("--openapi with --hono-in-front comes in a later release");
        assertThat(env.cwd.resolve("shop")).doesNotExist();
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
    void java_25_on_a_java_21_runtime_only_warns() {
        TestEnv env = new TestEnv(tmp);
        env.runtimeJava = 21;
        assertThat(env.run("shop", "--artifact-id", "shop", "--group-id", "org.acme", "--package", "org.acme.shop",
                "--java", "25", "--no-kafka", "--no-htmx-hono", "--no-hono-in-front", "--no-validation", "--no-openapi")).isEqualTo(0);
        assertThat(env.err()).contains("warning", "--java 25");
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
