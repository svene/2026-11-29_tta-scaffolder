package io.github.svene.ttascaffolder;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.function.Function;

/**
 * Asks for the Choices not yet given, one plain line each, in Setup guide order and wording. Given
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
        if (c.htmxHono == null) c.htmxHono = yesNo("HTML UI with htmx + Hono? (y/n) ");
        if (c.honoInFront == null) c.honoInFront = !c.htmxHono && yesNo("HTML UI rendered by a Hono Front server in front of Quarkus? (y/n) ");
        if (c.honoBehind == null) c.honoBehind = !c.htmxHono && !c.honoInFront && yesNo("HTML UI rendered by a Hono Render server behind Quarkus? (y/n) ");
        if (c.jablona == null) c.jablona = c.jablonaNeeded() && yesNo("HTML UI with Java templates (Jablona) that render in Quarkus? (y/n) ");
        if (c.validation == null) c.validation = yesNo("Input validation (parse, don't validate)? (y/n) ");
        if (c.openapi == null) c.openapi = c.openapiNeeded() && yesNo("OpenAPI spec first for the JSON API" + (c.htmxHono || c.honoInFront || c.honoBehind ? " and the view-model routes" : "") + "? (y/n) ");
        if (c.playwright == null) c.playwright = c.htmxHono || c.honoInFront || c.honoBehind ? yesNo("Playwright browser tests? (y/n) ") : false;
        return c;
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
