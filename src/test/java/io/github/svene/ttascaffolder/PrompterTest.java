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
        Script s = new Script("", "bad id", "", "org.acme", "", "maybe", "y", "n", "6", "2", "N", "n", "no");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();

        assertThat(s.prompts).containsExactly(
                "Artifact ID [shop]: ",
                "Group ID: ", "Group ID: ", "Group ID: ",
                "Java package [org.acme.shop]: ",
                "Kafka (inbound-kafka, outbound-kafka)? (y/n) ", "Kafka (inbound-kafka, outbound-kafka)? (y/n) ",
                "Avro channel with a schema registry (Apicurio, external-inbound-kafka)? (y/n) ",
                "HTML UI (1-5)? ", "HTML UI (1-5)? ",
                "Input validation (parse, don't validate)? (y/n) ",
                "OpenAPI spec first for the JSON API and the view-model routes? (y/n) ",
                "Playwright browser tests? (y/n) ");
        assertThat(c).isEqualTo(new Choices("org.acme", "shop", "org.acme.shop", true, false, Ui.HTMX_HONO, false, false, false));
        assertThat(out.toString(StandardCharsets.UTF_8).lines().toList()).containsExactly(
                "  use letters, digits, '.', '-' and '_' only, try again.",
                "  an answer is required, try again.",
                "  answer y or n (there is no default), try again.",
                "HTML UI:",
                "  1. none           no HTML UI",
                "  2. htmx-hono      htmx + Hono, rendered in the browser",
                "  3. hono-in-front  rendered by a Hono Front server in front of Quarkus",
                "  4. hono-behind    rendered by a Hono Render server behind Quarkus",
                "  5. jablona        Java templates (Jablona) that render in Quarkus",
                "  answer a number from 1 to 5 (there is no default), try again.");
    }

    @Test
    void package_answer_is_appended() {
        Script s = new Script("", "org.acme", "web", "n", "1", "n", "n");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(c.pkg()).isEqualTo("org.acme.web");
        assertThat(s.prompts).doesNotContain("Playwright browser tests? (y/n) ");
    }

    @Test
    void openapi_is_asked_after_validation() {
        Script s = new Script("", "org.acme", "", "n", "1", "y", "y");
        Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(s.prompts).endsWith("Input validation (parse, don't validate)? (y/n) ",
                "OpenAPI spec first for the JSON API? (y/n) ");
        assertThat(c.openapi()).isTrue();
    }

    @Test
    void each_ui_is_chosen_by_number_or_name_and_all_but_jablona_offer_openapi() {
        for (Ui ui : List.of(Ui.HTMX_HONO, Ui.HONO_IN_FRONT, Ui.HONO_BEHIND)) {
            for (String answer : List.of(String.valueOf(ui.ordinal() + 1), ui.value)) {
                Script s = new Script("", "org.acme", "", "n", answer, "n", "y", "y");
                Choices c = prompter(s).askMissing(new Choices.Partial(), "shop").complete();
                assertThat(s.prompts).endsWith("HTML UI (1-5)? ", "Input validation (parse, don't validate)? (y/n) ",
                        "OpenAPI spec first for the JSON API and the view-model routes? (y/n) ", "Playwright browser tests? (y/n) ");
                assertThat(c).isEqualTo(States.shop(false, ui, false, true, true));
            }
        }
        Script s = new Script("", "org.acme", "", "n", "5", "y", "y");
        assertThat(prompter(s).askMissing(new Choices.Partial(), "shop").complete()).isEqualTo(States.shop(false, Ui.JABLONA, true, false, true));
        assertThat(s.prompts).endsWith("HTML UI (1-5)? ", "Input validation (parse, don't validate)? (y/n) ", "Playwright browser tests? (y/n) ");
    }

    @Test
    void a_ui_that_does_not_go_with_a_given_choice_is_asked_again() {
        Choices.Partial p = States.shop(false, Ui.HTMX_HONO, false, true, true).toPartial();
        p.ui = null;
        Script s = new Script("1", "5", "4");
        assertThat(prompter(s).askMissing(p, "x").complete().ui()).isEqualTo(Ui.HONO_BEHIND);
        assertThat(out.toString(StandardCharsets.UTF_8)).contains("  --playwright needs an HTML UI", "  --openapi does not go with --ui jablona yet, try again.");
    }

    @Test
    void given_choices_are_not_asked() {
        Choices.Partial p = States.shop(false, Ui.HTMX_HONO, false, false, false).toPartial();
        p.playwright = null;
        p.kafka = null;
        Script s = new Script("y", "n");
        Choices c = prompter(s).askMissing(p, "x").complete();
        assertThat(s.prompts).containsExactly("Kafka (inbound-kafka, outbound-kafka)? (y/n) ", "Playwright browser tests? (y/n) ");
        assertThat(c.kafka()).isTrue();
    }

    @Test
    void avro_is_asked_only_after_a_yes_to_kafka() {
        Script yes = new Script("", "org.acme", "", "y", "y", "1", "n", "n");
        Choices c = prompter(yes).askMissing(new Choices.Partial(), "shop").complete();
        assertThat(yes.prompts).contains("Avro channel with a schema registry (Apicurio, external-inbound-kafka)? (y/n) ");
        assertThat(c.avro()).isTrue();

        Script no = new Script("", "org.acme", "", "n", "1", "n", "n");
        assertThat(prompter(no).askMissing(new Choices.Partial(), "shop").complete().avro()).isFalse();
        assertThat(no.prompts).doesNotContain("Avro channel with a schema registry (Apicurio, external-inbound-kafka)? (y/n) ");
    }

    @Test
    void end_of_input_throws() {
        assertThatThrownBy(() -> prompter(new Script("shop")).askMissing(new Choices.Partial(), "shop"))
                .isInstanceOf(Prompter.EndOfInputException.class);
    }
}
