package io.github.svene.ttascaffolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Writes the project: one commit per chosen step, each rendering the cumulative state into the same
 * working tree (clear the tracked files, render, {@code git add -A}, commit).
 */
public final class Generator {

    /** A step that failed; the commits before it stay and its partial render stays uncommitted. */
    public static final class StepFailedException extends RuntimeException {
        public final Step step;

        StepFailedException(Step step, Exception cause) {
            super(cause);
            this.step = step;
        }
    }

    private final Function<Map<String, Object>, Map<String, Renderer.OutputFile>> renderer;
    private final Map<String, String> gitEnv;

    public Generator(Function<Map<String, Object>, Map<String, Renderer.OutputFile>> renderer,
                     Map<String, String> gitEnv) {
        this.renderer = renderer;
        this.gitEnv = gitEnv;
    }

    public void generate(Path dir, Choices c, String scaffolderVersion) {
        Git git = new Git(dir, gitEnv);
        List<Step> steps = Step.chosen(c);
        for (Step step : steps) {
            try {
                if (step == Step.BARE) {
                    Files.createDirectories(dir);
                    git.init();
                } else {
                    git.clearTrackedFiles();
                }
                Renderer.write(dir, renderer.apply(Model.model(c, step, scaffolderVersion)));
                git.commitAll(step.commitMessage(c));
            } catch (Exception e) {
                throw new StepFailedException(step, e);
            }
        }
    }
}
