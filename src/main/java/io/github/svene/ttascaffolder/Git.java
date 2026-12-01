package io.github.svene.ttascaffolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The few git commands the Scaffolder runs, through the {@code git} on PATH. */
public final class Git {

    public static final class GitException extends RuntimeException {
        GitException(String message) {
            super(message);
        }
    }

    private final Path dir;
    private final Map<String, String> env;

    /** @param env extra environment for every git call (tests point {@code GIT_CONFIG_GLOBAL} elsewhere) */
    public Git(Path dir, Map<String, String> env) {
        this.dir = dir;
        this.env = env;
    }

    /** {@code null} when git is usable for commits here, else what is missing. */
    public String prerequisiteProblem() {
        try {
            run("--version");
        } catch (GitException e) {
            return "git is not on PATH";
        }
        for (String key : List.of("user.name", "user.email")) {
            try {
                if (run("config", key).isBlank()) return "git " + key + " is not set";
            } catch (GitException e) {
                return "git " + key + " is not set";
            }
        }
        return null;
    }

    public void init() {
        run("init", "--quiet");
    }

    /** Deletes every tracked file, so the next render starts from an empty tree. */
    public void clearTrackedFiles() throws IOException {
        for (String f : run("ls-files", "-z").split("\0")) {
            if (!f.isEmpty()) Files.deleteIfExists(dir.resolve(f));
        }
    }

    public void commitAll(String message) {
        run("add", "-A");
        run("commit", "--quiet", "-m", message);
    }

    public String run(String... args) {
        List<String> cmd = new ArrayList<>();
        cmd.add("git");
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(existing(dir).toFile()).redirectErrorStream(true);
        pb.environment().putAll(env);
        try {
            Process p = pb.start();
            p.getOutputStream().close();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int code = p.waitFor();
            if (code != 0) throw new GitException(String.join(" ", cmd) + " failed (exit " + code + "):\n" + out.strip());
            return out;
        } catch (IOException e) {
            throw new GitException(String.join(" ", cmd) + " could not run: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GitException(String.join(" ", cmd) + " was interrupted");
        }
    }

    /** The target may not exist yet when the prerequisites are checked: run in its nearest existing parent. */
    private static Path existing(Path p) {
        Path q = p.toAbsolutePath();
        while (q != null && !Files.isDirectory(q)) q = q.getParent();
        return q != null ? q : Path.of(".").toAbsolutePath();
    }
}
