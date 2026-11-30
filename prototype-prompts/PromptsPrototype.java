// PROTOTYPE, throwaway. Question: how do the Scaffolder's interactive questions, confirm screen and
// error messages read in a terminal? (wayfinder ticket "How do the interactive prompts and confirm screen read?")
//
// Run (JDK 21+, no build):   java prototype-prompts/PromptsPrototype.java [--variant a|b|c] [<target-dir>] [flags]
// Flags understood:          --group-id --artifact-id --package --java --[no-]kafka --[no-]htmx-hono
//                            --[no-]validation --[no-]playwright --choices <file> --yes --non-interactive
// Nothing is written: "generation" only prints what would happen. Non-interactive path: pipe stdin
// (e.g. `</dev/null`) or pass --non-interactive to see the missing-flags error.
//
// Variants (radically different on purpose):
//   a  "Setup guide"  plain one-line questions, [default] in brackets, the Setup guide's confirm screen
//   b  "Wizard"       numbered steps (3/9), a hint line under each question, confirm shows where each choice came from
//   c  "Recap"        terse `label ›` prompts, each answer echoed with ✓, confirm = choices block + commits + equivalent command

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class PromptsPrototype {
    static String variant = "a";
    static final BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
    static final Map<String, String> choices = new LinkedHashMap<>();   // key -> value
    static final Map<String, String> source = new HashMap<>();          // key -> "flag" | "file" | "prompt"
    static final List<String> ORDER = List.of("artifact-id", "group-id", "package", "java",
            "kafka", "htmx-hono", "validation", "playwright");
    static int step = 0, steps = 0;

    public static void main(String[] args) throws Exception {
        String target = null; boolean yes = false, nonInteractive = false;
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--variant" -> variant = args[++i];
                case "--yes" -> yes = true;
                case "--non-interactive" -> nonInteractive = true;
                case "--choices" -> loadChoices(Path.of(args[++i]));
                default -> {
                    if (a.startsWith("--no-")) put(a.substring(5), "false", "flag");
                    else if (a.startsWith("--") && List.of("kafka", "htmx-hono", "validation", "playwright").contains(a.substring(2)))
                        put(a.substring(2), "true", "flag");
                    else if (a.startsWith("--")) put(a.substring(2), args[++i], "flag");
                    else target = a;
                }
            }
        }
        Path dir = Path.of(target == null ? "." : target).toAbsolutePath().normalize();
        if (Files.isDirectory(dir) && Files.list(dir).findAny().isPresent()) {
            err("target directory is not empty: " + dir,
                "The Scaffolder only creates new projects. Pass an empty or missing directory: tta-scaffolder <dir>");
            System.exit(2);
        }
        if ("false".equals(choices.get("htmx-hono")) && "true".equals(choices.get("playwright"))) {
            err("--playwright needs --htmx-hono", "Playwright tests the htmx + Hono UI.");
            System.exit(2);
        }
        boolean interactive = System.console() != null && !nonInteractive;
        if (!interactive) { failMissing(dir); return; }

        steps = (int) ORDER.stream().filter(k -> !choices.containsKey(k)).count();
        intro(dir);
        ask("artifact-id", "Artifact ID", dir.getFileName().toString(), "Maven artifactId, also the project name.", PromptsPrototype::validId);
        ask("group-id", "Group ID", null, "Maven groupId, e.g. org.acme.", PromptsPrototype::validId);
        String suggested = choices.get("group-id") + "." + choices.get("artifact-id").replaceAll("[^A-Za-z0-9]", "").toLowerCase();
        ask("package", "Java package", suggested,
            "Root package. Starts with \"" + choices.get("group-id") + ".\" → used as is; anything else is appended to the group ID.",
            PromptsPrototype::validPackageAnswer);
        if (!choices.get("package").startsWith(choices.get("group-id") + ".") && "prompt".equals(source.get("package")))
            choices.put("package", choices.get("group-id") + "." + choices.get("package"));
        ask("java", "Java version (21 or 25)", "25", "Sets maven.compiler.release and .sdkmanrc.",
            v -> v.equals("21") || v.equals("25") ? null : "answer 21 or 25");
        yn("kafka", "Kafka consumers (inbound-kafka)?", "Adds the inbound-kafka Technology module with an example consumer.");
        yn("htmx-hono", "HTML UI with htmx + Hono?", "Adds inbound-http-json-vm, a guestbook example page, Bulma styling.");
        yn("validation", "Input validation (parse, don't validate)?", "Converts the examples to parse(); invalid input → 400 / logged skip.");
        if ("true".equals(choices.get("htmx-hono"))) yn("playwright", "Playwright browser tests?", "Adds e2e-playwright/ (needs Node via npm).");
        else choices.put("playwright", "false");

        confirmScreen(dir);
        if (!yes && !askYesNo(variant.equals("c") ? "Create it? (y/n) › " : "Create this project? (y/n) ")) {
            System.out.println("Nothing written.");
            System.exit(1);
        }
        System.out.println("\n(prototype: generation would run here, one commit per step, then the final report)");
    }

    // ---------- questions ----------

    interface Check { String problem(String v); }

    static void ask(String key, String label, String dflt, String hint, Check check) throws IOException {
        if (choices.containsKey(key)) { shownGiven(key, label); return; }
        step++;
        while (true) {
            String prompt = switch (variant) {
                case "a" -> label + (dflt != null ? " [" + dflt + "]" : "") + ": ";
                case "b" -> "\n(" + step + "/" + steps + ") " + label + "\n      " + dim(hint) + "\n      " + (dflt != null ? dim("Enter = " + dflt) + "  " : "") + "› ";
                default -> String.format("%-13s › ", shortLabel(key)) + (dflt != null ? dim("(" + dflt + ") ") : "");
            };
            System.out.print(prompt);
            String v = in.readLine();
            if (v == null) System.exit(2);
            v = v.trim();
            if (v.isEmpty() && dflt != null) v = dflt;
            if (v.isEmpty()) { again("an answer is required"); continue; }
            String p = check.problem(v);
            if (p != null) { again(p); continue; }
            put(key, v, "prompt");
            if (variant.equals("c")) System.out.println("\033[1A\r" + String.format("%-13s ✓ ", shortLabel(key)) + v + "\033[K");
            return;
        }
    }

    static void yn(String key, String q, String hint) throws IOException {
        if (choices.containsKey(key)) { shownGiven(key, q); return; }
        step++;
        String prompt = switch (variant) {
            case "a" -> q + " (y/n) ";
            case "b" -> "\n(" + step + "/" + steps + ") " + q + "\n      " + dim(hint) + "\n      y/n › ";
            default -> String.format("%-13s › ", shortLabel(key)) + dim("y/n ");
        };
        boolean b = askYesNo(prompt);
        put(key, String.valueOf(b), "prompt");
        if (variant.equals("c")) System.out.println("\033[1A\r" + String.format("%-13s ✓ ", shortLabel(key)) + (b ? "yes" : "no") + "\033[K");
    }

    static boolean askYesNo(String prompt) throws IOException {
        while (true) {
            System.out.print(prompt);
            String v = in.readLine();
            if (v == null) System.exit(2);
            v = v.trim().toLowerCase();
            if (v.equals("y") || v.equals("yes")) return true;
            if (v.equals("n") || v.equals("no")) return false;
            again("answer y or n (there is no default)");
        }
    }

    static void again(String why) {
        System.out.println(switch (variant) {
            case "a" -> "  " + why + ", try again.";
            case "b" -> "      " + red("✗ " + why);
            default -> red("  ✗ " + why);
        });
    }

    static void shownGiven(String key, String label) {
        if (variant.equals("a")) return;              // a: silently skip what flags/file answered
        String v = pretty(key);
        if (variant.equals("b")) System.out.println("\n" + dim("(given) " + label + ": " + v + "  ← " + from(key)));
        else System.out.println(String.format("%-13s ✓ ", shortLabel(key)) + v + dim("  (" + from(key) + ")"));
    }

    // ---------- screens ----------

    static void intro(Path dir) {
        switch (variant) {
            case "a" -> System.out.println("New TTA project in " + dir + "\n");
            case "b" -> System.out.println(bold("tta-scaffolder") + " · new Triptych Quarkus project\n" + dim("Target: " + dir) +
                    "\n" + dim(steps + " questions. Ctrl-C aborts, nothing is written before you confirm."));
            default -> System.out.println(bold("tta-scaffolder") + "  " + dim(dir.toString()));
        }
    }

    static List<String[]> commits() {
        List<String[]> l = new ArrayList<>();
        l.add(new String[]{"Bare project", "Bare project " + choices.get("artifact-id") + " (Quarkus 3.40.1.2, Java " + choices.get("java") + ")"});
        l.add(new String[]{"Triptych", "Apply triptych architecture"});
        if (on("kafka")) l.add(new String[]{"Kafka", "Add Kafka (inbound-kafka)"});
        if (on("htmx-hono")) l.add(new String[]{"htmx + Hono", "Add htmx + Hono frontend"});
        if (on("validation")) l.add(new String[]{"Validation", "Apply validation"});
        if (on("playwright")) l.add(new String[]{"Playwright", "Add Playwright browser tests"});
        return l;
    }

    static void confirmScreen(Path dir) {
        System.out.println();
        List<String[]> cs = commits();
        switch (variant) {
            case "a" -> {
                System.out.println("New project " + choices.get("group-id") + ":" + choices.get("artifact-id") + ", package "
                        + choices.get("package") + ", Java " + choices.get("java") + ", in " + dir);
                for (int i = 0; i < cs.size(); i++)
                    System.out.printf("  %d. %-22s commit: %s%n", i + 1, cs.get(i)[0], cs.get(i)[1]);
                System.out.println("Each step gets its own commit. Nothing is built; add --verify to run ./mvnw verify at the end.");
            }
            case "b" -> {
                System.out.println(bold("Review"));
                for (String k : ORDER) System.out.printf("  %-13s %-28s %s%n", shortLabel(k), pretty(k), dim(from(k)));
                System.out.println("\n" + bold("Commits") + dim("  (in " + dir + ")"));
                for (int i = 0; i < cs.size(); i++) System.out.printf("  %d. %s%n", i + 1, cs.get(i)[1]);
                System.out.println("\n" + dim("Not chosen: " + notChosen() + ". Each can be added later with its Technique skill."));
            }
            default -> {
                System.out.println(bold(choices.get("group-id") + ":" + choices.get("artifact-id")) + "  " + choices.get("package")
                        + "  Java " + choices.get("java") + "  → " + dir);
                for (String[] c : cs) System.out.println("  ● " + c[1]);
                System.out.println(dim("\nSame run, non-interactive:\n  " + command(dir)));
            }
        }
    }

    static void failMissing(Path dir) {
        List<String> missing = new ArrayList<>();
        for (String k : ORDER) {
            if (choices.containsKey(k)) continue;
            if (k.equals("playwright") && !"true".equals(choices.get("htmx-hono"))) continue;
            missing.add(switch (k) {
                case "java" -> "--java 21|25";
                case "kafka", "htmx-hono", "validation", "playwright" -> "--" + k + " | --no-" + k;
                default -> "--" + k + " <value>";
            });
        }
        if (missing.isEmpty()) { System.out.println("(prototype: all choices given, would generate without a confirm screen)"); return; }
        System.err.println("tta-scaffolder: missing choices (stdin is not a terminal, or --non-interactive):");
        for (String m : missing) System.err.println("  " + m);
        System.err.println("Pass them as flags or in --choices <file>. Example:\n  " + command(dir));
        System.exit(2);
    }

    // ---------- helpers ----------

    static void loadChoices(Path f) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f)) { p.load(r); }
        for (String k : p.stringPropertyNames()) if (!k.equals("scaffolder-version")) put(k, p.getProperty(k), "file");
    }
    static void put(String k, String v, String src) {
        if (source.containsKey(k) && source.get(k).equals("flag")) return;   // flags beat the file
        choices.put(k, v); source.put(k, src);
    }
    static boolean on(String k) { return "true".equals(choices.get(k)); }
    static String from(String k) {
        return switch (source.getOrDefault(k, "prompt")) { case "flag" -> "--" + k; case "file" -> "choices file"; default -> "answered"; };
    }
    static String pretty(String k) {
        String v = choices.get(k);
        return v == null ? "-" : v.equals("true") ? "yes" : v.equals("false") ? "no" : v;
    }
    static String shortLabel(String k) {
        return switch (k) { case "artifact-id" -> "artifact ID"; case "group-id" -> "group ID"; case "htmx-hono" -> "htmx + Hono"; default -> k; };
    }
    static String notChosen() {
        List<String> l = new ArrayList<>();
        for (String k : List.of("kafka", "htmx-hono", "validation", "playwright")) if (!on(k)) l.add(shortLabel(k));
        return l.isEmpty() ? "none" : String.join(", ", l);
    }
    static String command(Path dir) {
        StringBuilder sb = new StringBuilder("tta-scaffolder " + dir);
        for (String k : ORDER) {
            String v = choices.get(k);
            boolean bool = List.of("kafka", "htmx-hono", "validation", "playwright").contains(k);
            if (v == null && k.equals("playwright") && !on("htmx-hono")) continue;
            if (v == null) sb.append(bool ? " --[no-]" + k : " --" + k + " …");
            else if (v.equals("true")) sb.append(" --").append(k);
            else if (v.equals("false")) sb.append(" --no-").append(k);
            else sb.append(" --").append(k).append(' ').append(v);
        }
        return sb.toString();
    }
    static String validId(String v) {
        return v.matches("[A-Za-z0-9_.-]+") && !v.equals(".") && !v.equals("..") ? null : "use letters, digits, '.', '-', '_' only";
    }
    static String validPackageAnswer(String v) {
        String full = v.startsWith(choices.get("group-id") + ".") ? v : choices.get("group-id") + "." + v;
        return full.matches("[A-Za-z_$][\\w$]*(\\.[A-Za-z_$][\\w$]*)*") ? null : "\"" + full + "\" is not dot-separated Java identifiers";
    }
    static void err(String what, String hint) { System.err.println("tta-scaffolder: " + what + "\n  " + hint); }
    static String dim(String s) { return "\033[2m" + s + "\033[0m"; }
    static String bold(String s) { return "\033[1m" + s + "\033[0m"; }
    static String red(String s) { return "\033[31m" + s + "\033[0m"; }
}
