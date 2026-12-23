package io.github.svene.ttascaffolder;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Function;
import java.util.stream.Stream;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/** The {@code tta-scaffolder} command: collects the Choices, confirms, generates, optionally verifies, reports. */
@Command(name = "tta", mixinStandardHelpOptions = true, versionProvider = Main.Version.class,
        description = {"Creates a new Triptych Quarkus project, one git commit per step.",
                "tta diff --add <technique> prints the patch that adds a Technology or Technique to an existing project (see tta diff --help)."})
public final class Main {

    public static final int OK = 0;
    public static final int FAILED = 1;
    public static final int USAGE = 2;

    @Parameters(index = "0", arity = "0..1", paramLabel = "<target-dir>",
            description = "Where to create the project (new or empty). Default: the current directory, if empty.")
    String targetDir;

    @Option(names = "--group-id", paramLabel = "<group-id>") String groupId;
    @Option(names = "--artifact-id", paramLabel = "<artifact-id>", description = "Default: the target directory's name.") String artifactId;
    @Option(names = "--package", paramLabel = "<package>") String pkg;
    @Option(names = "--kafka", negatable = true, description = "Kafka (inbound-kafka, outbound-kafka).") Boolean kafka;
    @Option(names = "--avro", negatable = true, description = "An Avro channel in and out with a schema registry (Apicurio): a supplier's deliveries in, this app's delivery confirmations out, and a supplier surrogate (external-inbound-kafka); turns Kafka on.") Boolean avro;
    @Option(names = "--ui", paramLabel = "<ui>", converter = UiConverter.class, description = "The HTML UI: none, htmx-hono (htmx + Hono, rendered in the browser), hono-in-front (a Hono Front server in front of Quarkus renders), hono-behind (a Hono Render server behind Quarkus renders) or jablona (Java templates that render in Quarkus, no second server; not with --openapi or --playwright yet). The two with a second server bring a Kubernetes example.") Ui ui;
    @Option(names = "--validation", negatable = true, description = "Input validation (parse, don't validate).") Boolean validation;
    @Option(names = "--openapi", negatable = true, description = "OpenAPI spec first for the JSON API, and with an HTML UI for its view-model routes too.") Boolean openapi;
    @Option(names = "--playwright", negatable = true, description = "Playwright browser tests (needs --ui htmx-hono, hono-in-front or hono-behind).") Boolean playwright;
    @Option(names = "--choices", paramLabel = "<file>", description = "Load the Choices from a .tta-scaffolder.properties file; flags override it.") Path choicesFile;
    @Option(names = "--verify", description = "Run ./mvnw verify (and the Playwright tests) at the end.") boolean verify;
    @Option(names = "--yes", description = "Skip the confirm screen.") boolean yes;
    @Option(names = "--non-interactive", description = "Never ask: a Technology or Technique not named is off, and a missing group ID or package is an error.") boolean nonInteractive;

    /** Reads {@code --ui}. */
    static final class UiConverter implements CommandLine.ITypeConverter<Ui> {
        @Override
        public Ui convert(String value) {
            return Ui.of(value).orElseThrow(() -> new CommandLine.TypeConversionException(
                    "unknown HTML UI " + value + "; choose one of " + Ui.values(", ")));
        }
    }

    /** Everything a run touches outside its arguments, so tests can replace it. */
    public record Env(BufferedReader in, PrintStream out, PrintStream err, boolean terminal, Path cwd,
                      Map<String, String> gitEnv,
                      Function<Map<String, Object>, Map<String, Renderer.OutputFile>> renderer,
                      String version) {

        public static Env system() {
            return new Env(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)),
                    System.out, System.err, stdinIsTerminal(), Path.of("").toAbsolutePath(), Map.of(),
                    model -> new Renderer().render(model), Main.version());
        }
    }

    public static void main(String[] args) {
        System.exit(run(args, Env.system()));
    }

    public static int run(String[] args, Env env) {
        if (args.length > 0 && args[0].equals("diff")) return Diff.run(Arrays.copyOfRange(args, 1, args.length), env);
        Main m = new Main();
        CommandLine cl = new CommandLine(m);
        try {
            cl.parseArgs(args);
        } catch (CommandLine.UnmatchedArgumentException e) {
            // a chosen UI says more than the --no-… of the others
            String removed = e.getUnmatched().stream().filter(a -> uiOfRemovedFlag(a) != null)
                    .min(Comparator.comparing(a -> uiOfRemovedFlag(a) == Ui.NONE)).orElse(null);
            if (removed == null) return error(env, e.getMessage(), "See tta --help.", USAGE);
            return error(env, removed + " is no flag any more: --ui chooses the HTML UI", "use --ui " + uiOfRemovedFlag(removed).value, USAGE);
        } catch (CommandLine.ParameterException e) {
            return error(env, e.getMessage(), "See tta --help.", USAGE);
        }
        if (cl.isUsageHelpRequested()) {
            cl.usage(env.out());
            return OK;
        }
        if (cl.isVersionHelpRequested()) {
            env.out().println("tta " + env.version());
            return OK;
        }
        return m.execute(env);
    }

    /** Before 2.0 each HTML UI had a flag of its own, {@code --[no-]hono-behind}: what to pass to {@code --ui} instead, else null. */
    private static Ui uiOfRemovedFlag(String arg) {
        for (Ui u : Ui.real()) {
            if (arg.equals("--" + u.value)) return u;
            if (arg.equals("--no-" + u.value)) return Ui.NONE;
        }
        return null;
    }

    private int execute(Env env) {
        PrintStream out = env.out();
        Path dir = (targetDir != null ? env.cwd().resolve(targetDir) : env.cwd()).toAbsolutePath().normalize();

        Choices.Partial c = new Choices.Partial();
        if (choicesFile != null) {
            try {
                ChoicesFile.Loaded loaded = ChoicesFile.load(env.cwd().resolve(choicesFile));
                c = loaded.choices();
                if (loaded.scaffolderVersion() != null && !loaded.scaffolderVersion().equals(env.version()))
                    warn(env, choicesFile + " was written by tta " + loaded.scaffolderVersion()
                            + "; this is " + env.version() + ". Generating with " + env.version() + ".");
            } catch (NoSuchFileException e) {
                return error(env, "choices file not found: " + choicesFile, "Pass the path of a .tta-scaffolder.properties file.", USAGE);
            } catch (ChoicesFile.InvalidException e) {
                return error(env, e.getMessage(), e.hint, USAGE);
            } catch (IOException e) {
                return error(env, "cannot read " + choicesFile + ": " + e.getMessage(), "Check the path and its permissions.", USAGE);
            }
        }
        c.override(flags());

        boolean interactive = env.terminal() && !nonInteractive;
        String dirName = dir.getFileName() != null ? dir.getFileName().toString() : null;
        List<String> off = List.of();
        String example = null;
        if (!interactive) {
            if (c.artifactId == null && Choices.validId(dirName) == null) c.artifactId = dirName;
            example = Choices.command(dir.toString(), c);
            off = c.unnamed();
            c.turnOffUnnamed();
        }

        List<String> problems = c.problems();
        if (!problems.isEmpty()) {
            for (String p : problems.subList(0, problems.size() - 1)) env.err().println("tta: " + p);
            return error(env, problems.getLast(), "See tta --help.", USAGE);
        }
        if (!isEmptyOrMissing(dir)) {
            return error(env, "target directory is not empty: " + dir,
                    "The Scaffolder only creates new projects. Pass an empty or missing directory: tta <dir>", USAGE);
        }
        String gitProblem = new Git(dir, env.gitEnv()).prerequisiteProblem();
        if (gitProblem != null) {
            return error(env, gitProblem, "Install git and set git config --global user.name / user.email; every step is a commit.", FAILED);
        }

        Prompter prompter = new Prompter(Prompter.lines(env.in(), out), out);
        try {
            if (!interactive && !c.missingIds().isEmpty()) {
                env.err().println("tta: missing choices (stdin is not a terminal, or --non-interactive):");
                for (String f : c.missingIds()) env.err().println("  " + f);
                env.err().println("Pass them as flags or in --choices <file>. Example:");
                env.err().println("  " + example);
                return USAGE;
            }
            if (interactive && !(c.missingIds().isEmpty() && c.unnamed().isEmpty())) {
                out.println("New TTA project in " + dir);
                out.println();
                prompter.askMissing(c, dirName);
            }
            if (!off.isEmpty())
                out.println("Off, since not named: " + String.join(", ", off) + ". To add one later: ./ttaw diff --add, see docs/tta.md in the project.");
            Choices choices = c.complete();

            if (interactive && !yes) {
                out.println();
                confirmScreen(out, dir, choices);
                if (!prompter.yesNo("Create this project? (y/n) ")) {
                    out.println("Nothing written.");
                    return FAILED;
                }
            }
            return generate(env, dir, choices);
        } catch (Prompter.EndOfInputException e) {
            out.println();
            return error(env, "input ended before every question was answered", "Nothing was written.", USAGE);
        }
    }

    private int generate(Env env, Path dir, Choices choices) {
        try {
            new Generator(env.renderer(), env.gitEnv()).generate(dir, choices, env.version());
        } catch (Generator.StepFailedException e) {
            Throwable cause = e.getCause();
            env.err().println("tta: step " + e.step.label + " failed: " + cause);
            env.err().println("  The earlier commits stay; this step's partial files are uncommitted (git reset --hard undoes them).");
            env.err().println("  To reproduce (delete " + dir + " first), with tta " + env.version() + ":");
            env.err().println("  " + Choices.command(dir.toString(), choices.toPartial()));
            return FAILED;
        }
        if (verify) {
            List<List<String>> commands = new ArrayList<>();
            commands.add(List.of(".", "./mvnw", "verify"));
            if (choices.playwright()) {
                commands.add(List.of("e2e-playwright", "npm", "ci"));
                commands.add(List.of("e2e-playwright", "npm", "run", "install:browsers"));
                commands.add(List.of("e2e-playwright", "npm", "test"));
            }
            for (List<String> cmd : commands) {
                if (!runVerify(env, dir.resolve(cmd.getFirst()), cmd.subList(1, cmd.size()))) return FAILED;
            }
        }
        report(env, dir, choices);
        return OK;
    }

    private Choices.Partial flags() {
        Choices.Partial p = new Choices.Partial();
        p.groupId = groupId;
        p.artifactId = artifactId;
        p.pkg = pkg;
        p.kafka = kafka;
        p.avro = avro;
        p.ui = ui;
        p.validation = validation;
        p.openapi = openapi;
        p.playwright = playwright;
        return p;
    }

    private void confirmScreen(PrintStream out, Path dir, Choices c) {
        out.println("New project " + c.groupId() + ":" + c.artifactId() + ", package " + c.pkg() + ", Java " + Step.JAVA_VERSION + ", in " + dir);
        int i = 1;
        for (Step s : Step.chosen(c)) out.printf("  %d. %-22s commit: %s%n", i++, s.label, s.commitMessage(c));
        out.println(verify ? "Each step gets its own commit. ./mvnw verify runs once at the end."
                : "Each step gets its own commit. Nothing is built; add --verify to run ./mvnw verify at the end.");
        out.println("Same run, non-interactive:");
        out.println("  " + Choices.command(dir.toString(), c.toPartial()) + (verify ? " --verify" : ""));
    }

    private static boolean runVerify(Env env, Path workDir, List<String> cmd) {
        String shown = String.join(" ", cmd);
        env.out().println();
        env.out().println("Running " + shown + " in " + workDir);
        try {
            Process p = new ProcessBuilder(cmd).directory(workDir.toFile()).redirectErrorStream(true).start();
            p.getOutputStream().close();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                r.lines().forEach(env.out()::println);
            }
            int code = p.waitFor();
            if (code == 0) return true;
            error(env, shown + " failed (exit " + code + ") in " + workDir, "The project and its commits are kept; its output is above.", FAILED);
        } catch (IOException e) {
            error(env, shown + " could not run: " + e.getMessage(), "The project and its commits are kept.", FAILED);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            error(env, shown + " was interrupted", "The project and its commits are kept.", FAILED);
        }
        return false;
    }

    private static void report(Env env, Path dir, Choices c) {
        PrintStream out = env.out();
        out.println();
        out.println("Created " + dir);
        out.println();
        out.print(new Git(dir, env.gitEnv()).run("log", "--oneline"));
        out.println();
        out.println("Build and run (cd " + dir + "):");
        for (String line : readmeBuildCommands(dir)) out.println("  " + line);
        if (c.playwright()) out.println("  cd e2e-playwright && npm test");
        if (c.kafka()) out.println("Kafka's tests need Docker (Quarkus Dev Services start a broker).");
    }

    /** The lines of the first {@code sh} block under "## Build and run" in the generated README. */
    static List<String> readmeBuildCommands(Path dir) {
        List<String> lines;
        try {
            lines = Files.readAllLines(dir.resolve("README.md"));
        } catch (IOException e) {
            return List.of("./mvnw verify");
        }
        List<String> cmds = new ArrayList<>();
        boolean section = false, block = false;
        for (String l : lines) {
            if (l.startsWith("## ")) section = l.equals("## Build and run");
            else if (section && l.startsWith("```")) {
                if (block) return cmds;
                block = true;
            } else if (block) cmds.add(l);
        }
        return cmds.isEmpty() ? List.of("./mvnw verify") : cmds;
    }

    private static boolean isEmptyOrMissing(Path dir) {
        if (!Files.exists(dir)) return true;
        if (!Files.isDirectory(dir)) return false;
        try (Stream<Path> s = Files.list(dir)) {
            return s.findAny().isEmpty();
        } catch (IOException e) {
            return false;
        }
    }

    static int error(Env env, String what, String hint, int code) {
        env.err().println("tta: " + what);
        env.err().println("  " + hint);
        return code;
    }

    private static void warn(Env env, String what) {
        env.err().println("tta: warning: " + what);
    }

    /**
     * Whether stdin is an interactive terminal. {@link System#console()} can be non-null even when
     * stdin is redirected, so {@link Console#isTerminal()} decides.
     */
    static boolean stdinIsTerminal() {
        Console console = System.console();
        return console != null && console.isTerminal();
    }

    /** The Scaffolder's own version, filtered into a resource at build time. */
    static String version() {
        try (InputStream in = Main.class.getResourceAsStream("/tta-scaffolder-version.properties")) {
            Properties p = new Properties();
            if (in != null) p.load(in);
            return Objects.requireNonNullElse(p.getProperty("version"), "unknown");
        } catch (IOException e) {
            return "unknown";
        }
    }

    public static final class Version implements CommandLine.IVersionProvider {
        @Override
        public String[] getVersion() {
            return new String[]{"tta " + Main.version()};
        }
    }
}
