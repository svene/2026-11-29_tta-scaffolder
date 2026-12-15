package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The generated ./ttaw runs the tta version recorded in .tta-scaffolder.properties, through JBang. */
class TtawTest {

    @TempDir
    Path tmp;

    record Result(int exit, String out, String err) {}

    Result ttaw(Path project, Path cwd, boolean withJbang, String... args) throws Exception {
        Path bin = Files.createDirectories(tmp.resolve("bin"));
        Path jbang = bin.resolve("jbang");
        Files.deleteIfExists(jbang);
        if (withJbang) {
            Files.writeString(jbang, "#!/bin/sh\necho \"jbang $*\"\n");
            Files.setPosixFilePermissions(jbang, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
        var cmd = new java.util.ArrayList<>(List.of(project.resolve("ttaw").toString()));
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(cwd.toFile());
        pb.environment().put("PATH", bin + ":/usr/bin:/bin");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String err = new String(p.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(p.waitFor(), out, err);
    }

    Path project(String version) throws Exception {
        Path dir = Files.createDirectories(tmp.resolve("shop"));
        Path ttaw = dir.resolve("ttaw");
        Files.copy(States.goldenDir().resolve("bare/ttaw"), ttaw);
        Files.setPosixFilePermissions(ttaw, PosixFilePermissions.fromString("rwxr-xr-x"));
        Files.createDirectories(dir.resolve("core/src"));
        if (version != null)
            Files.writeString(dir.resolve(".tta-scaffolder.properties"), "group-id=org.acme\nscaffolder-version=" + version + "\nkafka=false\n");
        return dir;
    }

    @Test
    void runs_the_pinned_release_jar_with_the_arguments_from_any_subdirectory() throws Exception {
        Path dir = project("0.6.0");
        Result r = ttaw(dir, dir.resolve("core/src"), true, "diff", "--add", "kafka");
        assertThat(r.exit()).as(r.err()).isEqualTo(0);
        assertThat(r.out()).isEqualTo("jbang --quiet https://github.com/svene/2026-11-29_tta-scaffolder/releases/download/v0.6.0/tta-scaffolder.jar diff --add kafka\n");
    }

    @Test
    void without_a_recorded_version_it_exits_2() throws Exception {
        Path dir = project(null);
        Files.writeString(dir.resolve(".tta-scaffolder.properties"), "kafka=false\n");
        Result r = ttaw(dir, dir, true);
        assertThat(r.exit()).isEqualTo(2);
        assertThat(r.err()).contains("no scaffolder-version");
    }

    @Test
    void without_jbang_it_exits_2() throws Exception {
        Path dir = project("0.6.0");
        Result r = ttaw(dir, dir, false);
        assertThat(r.exit()).isEqualTo(2);
        assertThat(r.err()).contains("needs JBang");
    }
}
