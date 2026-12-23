package io.github.svene.ttascaffolder;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Asks for the Choices not yet given, one plain line each and a numbered list for the HTML UI, in Setup guide order. Given
 * Choices are neither asked nor echoed. An invalid answer gets one indented reason line and the same
 * question again.
 */
public final class Prompter {

    /** Where answers come from: stdin in a run, a script in tests. */
    public interface AnswerSource {
        /** Shows {@code prompt} and returns the answer line, or {@code null} at end of input. */
        String ask(String prompt);
    }

    /** End of input during a question. */
    public static final class EndOfInputException extends RuntimeException {
    }

    /** Reads answers from a reader, printing each prompt without a newline. */
    public static AnswerSource lines(BufferedReader in, PrintStream out) {
        return prompt -> {
            out.print(prompt);
            out.flush();
            try {
                return in.readLine();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        };
    }

    private final AnswerSource answers;
    private final PrintStream out;

    public Prompter(AnswerSource answers, PrintStream out) {
        this.answers = answers;
        this.out = out;
    }

    /** Fills every missing Choice of {@code c}; {@code defaultArtifactId} is the target directory's name. */
    public Choices.Partial askMissing(Choices.Partial c, String defaultArtifactId) {
        if (c.artifactId == null) c.artifactId = text("Artifact ID", defaultArtifactId, Choices::validId);
        if (c.groupId == null) c.groupId = text("Group ID", null, Choices::validId);
        if (c.pkg == null) {
            String groupId = c.groupId;
            String answer = text("Java package", Choices.suggestedPackage(c.groupId, c.artifactId),
                    a -> Choices.validPackage(Choices.packageFromAnswer(groupId, a)));
            c.pkg = Choices.packageFromAnswer(c.groupId, answer);
        }
        if (c.kafka == null) c.kafka = yesNo("Kafka (inbound-kafka, outbound-kafka)? (y/n) ");
        if (c.avro == null) c.avro = c.kafka && yesNo("Avro channel with a schema registry (Apicurio, external-inbound-kafka)? (y/n) ");
        if (c.ui == null) c.ui = ui(c);
        if (c.validation == null) c.validation = yesNo("Input validation (parse, don't validate)? (y/n) ");
        if (c.openapi == null) c.openapi = c.openapiNeeded() && yesNo("OpenAPI spec first for the JSON API" + (c.ui != Ui.NONE ? " and the view-model routes" : "") + "? (y/n) ");
        if (c.playwright == null) c.playwright = c.playwrightNeeded() && yesNo("Playwright browser tests? (y/n) ");
        return c;
    }

    /** One numbered list, no default. An answer that does not go with a given Choice, e.g. none with {@code --playwright}, is invalid. */
    private Ui ui(Choices.Partial c) {
        Ui[] uis = Ui.values();
        out.println("HTML UI:");
        for (Ui u : uis) out.printf("  %d. %-14s %s%n", u.ordinal() + 1, u.value, u.description);
        while (true) {
            String a = next("HTML UI (1-" + uis.length + ")? ").trim();
            Ui u = a.matches("[1-9]") && Integer.parseInt(a) <= uis.length ? uis[Integer.parseInt(a) - 1] : Ui.of(a).orElse(null);
            if (u == null) {
                again("answer a number from 1 to " + uis.length + " (there is no default)");
                continue;
            }
            c.ui = u;
            List<String> problems = c.problems();
            if (problems.isEmpty()) return u;
            c.ui = null;
            again(problems.getFirst());
        }
    }

    private String text(String label, String dflt, Function<String, String> problem) {
        String prompt = label + (dflt != null ? " [" + dflt + "]" : "") + ": ";
        while (true) {
            String a = next(prompt).trim();
            if (a.isEmpty() && dflt != null) a = dflt;
            String p = a.isEmpty() ? "an answer is required" : problem.apply(a);
            if (p == null) return a;
            again(p);
        }
    }

    /** A y/n question with no default. */
    public boolean yesNo(String prompt) {
        while (true) {
            String a = next(prompt).trim().toLowerCase(Locale.ROOT);
            if (a.equals("y") || a.equals("yes")) return true;
            if (a.equals("n") || a.equals("no")) return false;
            again("answer y or n (there is no default)");
        }
    }

    private String next(String prompt) {
        String a = answers.ask(prompt);
        if (a == null) throw new EndOfInputException();
        return a;
    }

    private void again(String why) {
        out.println("  " + why + ", try again.");
    }
}
