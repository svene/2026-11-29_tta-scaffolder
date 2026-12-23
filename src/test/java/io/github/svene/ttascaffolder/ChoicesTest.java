package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChoicesTest {

    @Test
    void package_suggestion_strips_non_alphanumerics_and_lower_cases() {
        assertThat(Choices.suggestedPackage("org.acme", "My-Shop_2")).isEqualTo("org.acme.myshop2");
    }

    @Test
    void package_answer_with_group_prefix_is_whole_package_else_appended() {
        assertThat(Choices.packageFromAnswer("org.acme", "org.acme.web")).isEqualTo("org.acme.web");
        assertThat(Choices.packageFromAnswer("org.acme", "web")).isEqualTo("org.acme.web");
        assertThat(Choices.packageFromAnswer("org.acme", "com.other")).isEqualTo("org.acme.com.other");
        assertThat(Choices.packageFromAnswer("org.acme", "org.acmeweb")).isEqualTo("org.acme.org.acmeweb");
    }

    @Test
    void ids_and_packages_are_validated() {
        assertThat(Choices.validId("org.acme")).isNull();
        assertThat(Choices.validId("a b")).isNotNull();
        assertThat(Choices.validId("..")).isNotNull();
        assertThat(Choices.validId("x/y")).isNotNull();
        assertThat(Choices.validPackage("org.acme.shop")).isNull();
        assertThat(Choices.validPackage("org.acme.class")).isNotNull();
        assertThat(Choices.validPackage("org.1acme")).isNotNull();
        assertThatThrownBy(() -> States.shop(false, Ui.NONE, false, false, true))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(Choices.PLAYWRIGHT_NEEDS_UI);
        assertThatThrownBy(() -> States.shop(false, true, Ui.NONE, false, false, false))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("avro needs kafka");
        assertThatThrownBy(() -> States.shop(false, Ui.JABLONA, false, true, false))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(Choices.JABLONA_WITHOUT_OPENAPI);
    }

    @Test
    void avro_turns_kafka_on_unless_the_same_source_says_no() {
        Choices.Partial avro = new Choices.Partial();
        avro.avro = true;
        assertThat(new Choices.Partial().override(avro).kafka).isTrue();
        Choices.Partial file = States.shop(false, Ui.NONE, false, false, false).toPartial();
        assertThat(file.override(avro).kafka).isTrue();
        assertThat(file.problems()).isEmpty();

        Choices.Partial noKafka = new Choices.Partial();
        noKafka.kafka = false;
        assertThat(file.override(noKafka).problems()).singleElement().asString().startsWith("--avro needs Kafka");
        noKafka.avro = true;
        assertThat(new Choices.Partial().override(noKafka).problems()).singleElement().asString().startsWith("--avro needs Kafka");
    }

    @Test
    void flag_problems() {
        Choices.Partial p = new Choices.Partial();
        p.groupId = "a b";
        p.ui = Ui.NONE;
        p.playwright = true;
        assertThat(p.problems()).hasSize(2)
                .anySatisfy(s -> assertThat(s).startsWith("--group-id"))
                .anySatisfy(s -> assertThat(s).startsWith("--playwright needs an HTML UI"));
        for (Ui ui : List.of(Ui.HTMX_HONO, Ui.HONO_IN_FRONT, Ui.HONO_BEHIND)) {
            Choices.Partial ok = States.shop(false, ui, false, true, true).toPartial();
            assertThat(ok.problems()).isEmpty();
        }
    }

    @Test
    void missing_ids_and_unnamed_techniques_in_question_order() {
        Choices.Partial p = new Choices.Partial();
        assertThat(p.missingIds()).containsExactly("--artifact-id <artifact-id>", "--group-id <group-id>", "--package <package>");
        assertThat(p.unnamed()).containsExactly("kafka", "avro", "ui", "validation", "openapi", "playwright");
        p.kafka = false;
        p.ui = Ui.NONE;
        assertThat(p.unnamed()).containsExactly("validation", "openapi");
        p.ui = Ui.JABLONA;
        assertThat(p.unnamed()).containsExactly("validation", "playwright");
        p.ui = Ui.HONO_BEHIND;
        assertThat(p.unnamed()).containsExactly("validation", "openapi", "playwright");
    }

    @Test
    void what_is_unnamed_is_turned_off() {
        Choices.Partial p = new Choices.Partial();
        p.groupId = "org.acme";
        p.artifactId = "shop";
        p.pkg = "org.acme.shop";
        p.validation = true;
        p.turnOffUnnamed();
        assertThat(p.complete()).isEqualTo(States.shop(false, Ui.NONE, true, false, false));
    }

    @Test
    void jablona_goes_with_playwright_but_not_with_openapi_yet() {
        Choices.Partial p = new Choices.Partial();
        p.ui = Ui.JABLONA;
        p.openapi = true;
        p.playwright = true;
        assertThat(p.problems()).containsExactly("--openapi does not go with --ui jablona yet");
    }

    @Test
    void hono_behind_renders_the_shared_directories_and_its_own_layer() {
        Choices c = States.shop(true, Ui.HONO_BEHIND, false, false, false);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.KAFKA, Step.HONO_BEHIND);
        Map<String, Object> m = Model.model(c, "1");
        assertThat(m.get("layers")).isEqualTo(List.of("bare", "triptych", "kafka", "http-json-vm", "hono-templates", "browser-code", "ui-hono",
                "quarkus-pages", "hono-behind"));
        assertThat(m).containsEntry("honoBehind", true).containsEntry("honoInFront", false).containsEntry("uiHono", true)
                .containsEntry("httpJsonVm", true).containsEntry("honoServer", "Render server").containsEntry("ui", "hono-behind");
    }

    @Test
    void jablona_renders_the_shared_directories_without_hono_and_its_own_layer() {
        Choices c = States.shop(false, Ui.JABLONA, true, false, false);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.JABLONA, Step.VALIDATION);
        assertThat(Step.JABLONA.commitMessage(c)).isEqualTo("Add Jablona (Java templates, ui-browser)");
        Map<String, Object> m = Model.model(c, "1");
        assertThat(m.get("layers")).isEqualTo(List.of("bare", "triptych", "http-json-vm", "browser-code", "quarkus-pages", "jablona", "validation"));
        assertThat(m).containsEntry("jablona", true).containsEntry("httpJsonVm", true).containsEntry("honoTemplates", false)
                .containsEntry("uiHono", false).containsEntry("browserModule", "ui-browser").containsEntry("serverHtml", true)
                .containsEntry("quarkusPages", true).containsEntry("oneServer", true);
    }

    @Test
    void command_shows_given_values_and_placeholders() {
        Choices.Partial p = new Choices.Partial();
        p.artifactId = "shop";
        p.kafka = true;
        assertThat(Choices.command("/d", p)).isEqualTo("tta /d --artifact-id shop --group-id <group-id> --package <package> --kafka");
        assertThat(Choices.command("/d", States.allYes().toPartial())).isEqualTo("tta /d --artifact-id shop"
                + " --group-id org.acme --package org.acme.shop --kafka --no-avro --ui htmx-hono --validation --no-openapi --playwright");
        assertThat(Choices.command("/d", States.shop(false, Ui.NONE, false, false, false).toPartial()))
                .endsWith(" --no-kafka --ui none --no-validation --no-openapi");
    }

    @Test
    void steps_commit_messages_and_prefix_sequence() {
        Choices c = States.shop(true, Ui.NONE, true, false, false);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.KAFKA, Step.VALIDATION);
        assertThat(Step.chosen(c).stream().map(s -> s.commitMessage(c))).containsExactly(
                "Bare project shop (Quarkus 3.40.2.1, Java 25)", "Apply triptych architecture",
                "Add Kafka (inbound-kafka, outbound-kafka)", "Apply validation");
        assertThat(Step.chosen(c).stream().map(s -> States.name(Model.layers(c, s))))
                .containsExactly("bare", "triptych", "kafka", "kafka+validation");
    }

    @Test
    void hono_in_front_renders_the_shared_directories_and_its_own_layer() {
        Choices c = States.shop(false, Ui.HONO_IN_FRONT, true, false, true);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.HONO_IN_FRONT, Step.VALIDATION, Step.PLAYWRIGHT);
        Map<String, Object> m = Model.model(c, Step.PLAYWRIGHT, "1");
        assertThat(m.get("layers")).isEqualTo(List.of("bare", "triptych", "http-json-vm", "hono-templates", "browser-code", "ui-hono",
                "hono-in-front", "validation", "playwright"));
        assertThat(m).containsEntry("honoInFront", true).containsEntry("htmxHono", false).containsEntry("httpJsonVm", true);
    }

    @Test
    void model_selects_layers_and_flags_for_a_prefix() {
        Map<String, Object> m = Model.model(States.allYes(), Step.HTMX_HONO, "1.0.0");
        assertThat(m.get("layers")).isEqualTo(List.of("bare", "triptych", "kafka", "http-json-vm", "hono-templates", "htmx-hono"));
        // the state before the UI's step has none, though the Choices do
        assertThat(m).containsEntry("ui", "htmx-hono");
        assertThat(Model.model(States.allYes(), Step.KAFKA, "1.0.0")).containsEntry("ui", "none");
        assertThat(m).containsEntry("triptych", true).containsEntry("kafka", true).containsEntry("htmxHono", true)
                .containsEntry("validation", false).containsEntry("playwright", false)
                .containsEntry("pkgPath", "org/acme/shop")
                .containsEntry("scaffolderVersion", "1.0.0");
        assertThat(Model.model(States.shop(false, Ui.NONE, false, false, false), Step.BARE, "1").get("layers"))
                .isEqualTo(List.of("bare"));
    }

    @Test
    void steps_with_avro() {
        Choices c = States.shop(true, true, Ui.NONE, true, false, false);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.KAFKA, Step.AVRO, Step.VALIDATION);
        assertThat(Step.AVRO.commitMessage(c)).isEqualTo("Add Avro (Apicurio Registry, external-inbound-kafka)");
        assertThat(Model.model(c, Step.KAFKA, "1")).containsEntry("kafka", true).containsEntry("avro", false);
        assertThat(Model.model(c, Step.AVRO, "1")).containsEntry("avro", true).containsEntry("validation", false);
    }

    @Test
    void there_are_65_states_with_distinct_names() {
        assertThat(States.all()).hasSize(69);
        assertThat(States.all().stream().map(States.State::name).distinct()).hasSize(69);
        assertThat(States.all().stream().map(States.State::name)).contains("kafka+avro", "kafka+avro+validation", "kafka+avro+openapi", "kafka+avro+validation+openapi");
    }
}
