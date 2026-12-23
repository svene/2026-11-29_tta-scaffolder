package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.Test;

class PrompterTest {

    /** Answers from a script; records every prompt shown. */
    static final class Script implements Prompter.AnswerSource {
        final Deque<String> answers;
        final List<String> prompts = new ArrayList<>();

        Script(String... answers) {
            this.answers = new ArrayDeque<>(List.of(answers));
        }

        @Override
        public String ask(String prompt) {
            prompts.add(prompt);
            return answers.poll();
        }
    }

    final ByteArrayOutputStream out = new ByteArrayOutputStream();

    Prompter prompter(Script s) {
        return new Prompter(s, new PrintStream(out, true, StandardCharsets.UTF_8));
    }

    @Test
    void walks_every_prompt_with_defaults_and_retries() {
        Script s = new Script("", "bad id", "", "org.acme", "", "maybe", "y", "n", "yes", "N", "n", "no");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();

        assertThat(s.prompts).containsExactly(
                "Artifact ID [shop]: ",
                "Group ID: ", "Group ID: ", "Group ID: ",
                "Java package [org.acme.shop]: ",
                "Kafka (inbound-kafka, outbound-kafka)? (y/n) ", "Kafka (inbound-kafka, outbound-kafka)? (y/n) ",
                "Avro channel with a schema registry (Apicurio, external-inbound-kafka)? (y/n) ",
                "HTML UI with htmx + Hono? (y/n) ",
                "Input validation (parse, don't validate)? (y/n) ",
                "OpenAPI spec first for the JSON API and the view-model routes? (y/n) ",
                "Playwright browser tests? (y/n) ");
        assertThat(c).isEqualTo(new Choices("org.acme", "shop", "org.acme.shop", true, false, true, false, false, false, false, false, false));
        assertThat(out.toString(StandardCharsets.UTF_8).lines().toList()).containsExactly(
                "  use letters, digits, '.', '-' and '_' only, try again.",
                "  an answer is required, try again.",
                "  answer y or n (there is no default), try again.");
    }

    @Test
    void package_answer_is_appended() {
        Script s = new Script("", "org.acme", "web", "n", "n", "n", "n", "n", "n", "n");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(c.pkg()).isEqualTo("org.acme.web");
        assertThat(s.prompts).doesNotContain("Playwright browser tests? (y/n) ");
    }

    @Test
    void openapi_is_asked_after_validation() {
        Script s = new Script("", "org.acme", "", "n", "n", "n", "n", "n", "y", "y");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(s.prompts).endsWith("Input validation (parse, don't validate)? (y/n) ",
                "OpenAPI spec first for the JSON API? (y/n) ");
        assertThat(c.openapi()).isTrue();
    }

    @Test
    void hono_in_front_is_asked_only_without_htmx_hono_and_then_offers_playwright() {
        Script s = new Script("", "org.acme", "", "n", "n", "y", "n", "y", "y");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(s.prompts).endsWith("HTML UI with htmx + Hono? (y/n) ",
                "HTML UI rendered by a Hono Front server in front of Quarkus? (y/n) ",
                "Input validation (parse, don't validate)? (y/n) ",
                "OpenAPI spec first for the JSON API and the view-model routes? (y/n) ", "Playwright browser tests? (y/n) ");
        assertThat(c.honoInFront()).isTrue();
        assertThat(c.openapi()).isTrue();
        assertThat(c.playwright()).isTrue();
    }

    @Test
    void hono_behind_is_asked_after_a_no_to_the_other_two_and_then_offers_playwright() {
        Script s = new Script("", "org.acme", "", "n", "n", "n", "y", "n", "y", "y");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(s.prompts).endsWith("HTML UI with htmx + Hono? (y/n) ",
                "HTML UI rendered by a Hono Front server in front of Quarkus? (y/n) ",
                "HTML UI rendered by a Hono Render server behind Quarkus? (y/n) ",
                "Input validation (parse, don't validate)? (y/n) ",
                "OpenAPI spec first for the JSON API and the view-model routes? (y/n) ", "Playwright browser tests? (y/n) ");
        assertThat(c.honoBehind()).isTrue();
        assertThat(c.openapi()).isTrue();
        assertThat(c.playwright()).isTrue();
    }

    @Test
    void jablona_is_asked_after_a_no_to_the_other_three_and_then_neither_openapi_nor_playwright() {
        Script s = new Script("", "org.acme", "", "n", "n", "n", "n", "y", "y");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(s.prompts).endsWith("HTML UI rendered by a Hono Render server behind Quarkus? (y/n) ",
                "HTML UI with Java templates (Jablona) that render in Quarkus? (y/n) ",
                "Input validation (parse, don't validate)? (y/n) ");
        assertThat(c).isEqualTo(States.jablona(false, true));
    }

    @Test
    void given_choices_are_not_asked() {
        Choices.Partial p = States.shop(false, true, false, false).toPartial();
        p.playwright = null;
        p.kafka = null;
        Script s = new Script("y", "n");
        Choices c = prompter(s).askMissing(p, "x").complete();
        assertThat(s.prompts).containsExactly("Kafka (inbound-kafka, outbound-kafka)? (y/n) ", "Playwright browser tests? (y/n) ");
        assertThat(c.kafka()).isTrue();
    }

    @Test
    void avro_is_asked_only_after_a_yes_to_kafka() {
        Script yes = new Script("", "org.acme", "", "y", "y", "n", "n", "n", "n", "n", "n");
        Choices c = prompter(yes).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(yes.prompts).contains("Avro channel with a schema registry (Apicurio, external-inbound-kafka)? (y/n) ");
        assertThat(c.avro()).isTrue();

        Script no = new Script("", "org.acme", "", "n", "n", "n", "n", "n", "n", "n");
        assertThat(prompter(no).askMissing(new Choices.Partial(), "shop").complete().avro()).isFalse();
        assertThat(no.prompts).doesNotContain("Avro channel with a schema registry (Apicurio, external-inbound-kafka)? (y/n) ");
    }

    @Test
    void end_of_input_throws() {
        assertThatThrownBy(() -> prompter(new Script("shop")).askMissing(new Choices.Partial(), "shop"))
                .isInstanceOf(Prompter.EndOfInputException.class);
    }
}
