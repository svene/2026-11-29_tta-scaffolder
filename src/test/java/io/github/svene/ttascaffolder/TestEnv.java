package io.github.svene.ttascaffolder;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Function;

/** A {@link Main.Env} for tests: scripted stdin, captured output, a private git config. */
final class TestEnv {

    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    final ByteArrayOutputStream err = new ByteArrayOutputStream();
    final Path cwd;
    final Map<String, String> gitEnv;
    Function<Map<String, Object>, Map<String, Renderer.OutputFile>> renderer = m -> new Renderer().render(m);
    boolean terminal;
    String stdin = "";
    int runtimeJava = 25;

    TestEnv(Path tmp) {
        try {
            cwd = Files.createDirectories(tmp.resolve("work"));
            Path config = tmp.resolve("gitconfig");
            Files.writeString(config, "[user]\n\tname = Test\n\temail = test@example.invalid\n[init]\n\tdefaultBranch = main\n");
            gitEnv = gitEnv(config);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Map<String, String> gitEnv(Path globalConfig) {
        return Map.of("GIT_CONFIG_GLOBAL", globalConfig.toString(), "GIT_CONFIG_NOSYSTEM", "1");
    }

    int run(String... args) {
        Main.Env env = new Main.Env(new BufferedReader(new StringReader(stdin)),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8),
                terminal, cwd, gitEnv, renderer, States.VERSION, runtimeJava);
        return Main.run(args, env);
    }

    String out() {
        return out.toString(StandardCharsets.UTF_8);
    }

    String err() {
        return err.toString(StandardCharsets.UTF_8);
    }
}
