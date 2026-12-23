package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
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
        assertThatThrownBy(() -> new Choices("org.acme", "shop", "org.acme.shop", false, false, false, false, false, false, false, false, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Choices("org.acme", "shop", "org.acme.shop", false, false, true, true, false, false, false, false, false))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(Choices.ONE_HTML_UI);
        assertThatThrownBy(() -> new Choices("org.acme", "shop", "org.acme.shop", false, true, false, false, false, false, false, false, false))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("avro needs kafka");
    }

    @Test
    void avro_needs_kafka() {
        Choices.Partial p = new Choices.Partial();
        p.kafka = false;
        p.avro = true;
        assertThat(p.problems()).containsExactly("--avro needs --kafka: the Avro channel is a Kafka channel");
        assertThat(p.missingFlags()).doesNotContain("--avro | --no-avro");
        p.kafka = null;
        assertThat(p.problems()).isEmpty();
        p.avro = null;
        assertThat(p.missingFlags()).containsSequence("--kafka | --no-kafka", "--avro | --no-avro");
    }

    @Test
    void flag_problems() {
        Choices.Partial p = new Choices.Partial();
        p.groupId = "a b";
        p.htmxHono = false;
        p.honoInFront = false;
        p.honoBehind = false;
        p.playwright = true;
        assertThat(p.problems()).hasSize(2)
                .anySatisfy(s -> assertThat(s).startsWith("--group-id"))
                .anySatisfy(s -> assertThat(s).startsWith("--playwright needs --htmx-hono, --hono-in-front or --hono-behind"));
    }

    @Test
    void missing_flags_in_question_order_and_playwright_only_with_an_html_ui() {
        Choices.Partial p = new Choices.Partial();
        assertThat(p.missingFlags()).containsExactly("--artifact-id <artifact-id>", "--group-id <group-id>",
                "--package <package>", "--kafka | --no-kafka", "--avro | --no-avro",
                "--htmx-hono | --no-htmx-hono", "--hono-in-front | --no-hono-in-front", "--hono-behind | --no-hono-behind", "--jablona | --no-jablona", "--validation | --no-validation", "--openapi | --no-openapi", "--playwright | --no-playwright");
        p.htmxHono = false;
        assertThat(p.missingFlags()).contains("--playwright | --no-playwright", "--openapi | --no-openapi");
        p.honoInFront = false;
        assertThat(p.missingFlags()).contains("--hono-behind | --no-hono-behind", "--playwright | --no-playwright");
        p.honoBehind = false;
        assertThat(p.missingFlags()).doesNotContain("--playwright | --no-playwright").contains("--openapi | --no-openapi");
        p.honoBehind = null;
        p.honoInFront = true;
        assertThat(p.missingFlags()).contains("--openapi | --no-openapi", "--playwright | --no-playwright");
        p.honoInFront = null;
        p.htmxHono = true;
        assertThat(p.missingFlags()).contains("--openapi | --no-openapi").doesNotContain("--hono-in-front | --no-hono-in-front", "--hono-behind | --no-hono-behind");
        p.htmxHono = false;
        p.honoInFront = true;
        assertThat(p.missingFlags()).doesNotContain("--hono-behind | --no-hono-behind");
    }

    @Test
    void hono_behind_excludes_the_other_html_uis_and_goes_with_playwright() {
        for (Consumer<Choices.Partial> other : List.<Consumer<Choices.Partial>>of(p -> p.htmxHono = true, p -> p.honoInFront = true)) {
            Choices.Partial p = States.shop(false, false, false, false, true, false, false, false).toPartial();
            assertThat(p.problems()).isEmpty();
            other.accept(p);
            assertThat(p.problems()).singleElement().asString().contains("--hono-behind");
            assertThatThrownBy(p::complete).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("hono-behind");
        }
        Choices.Partial p = new Choices.Partial();
        p.htmxHono = false;
        p.honoInFront = false;
        p.honoBehind = true;
        assertThat(p.missingFlags()).contains("--openapi | --no-openapi", "--playwright | --no-playwright");
        assertThat(Choices.command("/d", p)).endsWith("--no-htmx-hono --no-hono-in-front --hono-behind --[no-]validation --[no-]openapi --[no-]playwright");
        p.playwright = true;
        assertThat(p.problems()).isEmpty();
    }

    @Test
    void hono_behind_renders_the_shared_directories_and_its_own_layer() {
        Choices c = States.shop(true, false, false, false, true, false, false, false);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.KAFKA, Step.HONO_BEHIND);
        Map<String, Object> m = Model.model(c, "1");
        assertThat(m.get("layers")).isEqualTo(List.of("bare", "triptych", "kafka", "http-json-vm", "hono-templates", "browser-code", "ui-hono",
                "quarkus-pages", "hono-behind"));
        assertThat(m).containsEntry("honoBehind", true).containsEntry("honoInFront", false).containsEntry("uiHono", true)
                .containsEntry("httpJsonVm", true).containsEntry("honoServer", "Render server");
    }

    @Test
    void jablona_excludes_the_other_html_uis() {
        for (Consumer<Choices.Partial> other : List.<Consumer<Choices.Partial>>of(p -> p.htmxHono = true, p -> p.honoInFront = true, p -> p.honoBehind = true)) {
            Choices.Partial p = States.jablona(false, false).toPartial();
            assertThat(p.problems()).isEmpty();
            other.accept(p);
            assertThat(p.problems()).singleElement().asString().contains("--jablona", "exclude each other");
            assertThatThrownBy(p::complete).isInstanceOf(IllegalArgumentException.class).hasMessage(Choices.ONE_HTML_UI);
        }
    }

    @Test
    void jablona_does_not_go_with_openapi_or_playwright_yet() {
        Choices.Partial p = new Choices.Partial();
        p.htmxHono = false;
        p.honoInFront = false;
        p.honoBehind = false;
        assertThat(p.missingFlags()).contains("--jablona | --no-jablona");
        p.jablona = true;
        assertThat(p.missingFlags()).contains("--validation | --no-validation")
                .doesNotContain("--openapi | --no-openapi", "--playwright | --no-playwright");
        assertThat(Choices.command("/d", p)).endsWith("--no-hono-behind --jablona --[no-]validation");
        p.openapi = true;
        assertThat(p.problems()).containsExactly("--openapi does not go with --jablona yet");
        p.playwright = true;
        assertThat(p.problems()).containsExactly("--openapi does not go with --jablona yet", "--playwright does not go with --jablona yet");
        p.jablona = null;
        p.playwright = null;
        // OpenAPI is given already, so there is nothing to ask about Jablona.
        assertThat(p.missingFlags()).doesNotContain("--jablona | --no-jablona");
        assertThatThrownBy(() -> new Choices("org.acme", "shop", "org.acme.shop", false, false, false, false, false, true, false, true, false))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(Choices.JABLONA_ALONE);
    }

    @Test
    void jablona_renders_the_shared_directories_without_hono_and_its_own_layer() {
        Choices c = States.jablona(false, true);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.JABLONA, Step.VALIDATION);
        assertThat(Step.JABLONA.commitMessage(c)).isEqualTo("Add Jablona (Java templates, ui-browser)");
        Map<String, Object> m = Model.model(c, "1");
        assertThat(m.get("layers")).isEqualTo(List.of("bare", "triptych", "http-json-vm", "browser-code", "quarkus-pages", "jablona", "validation"));
        assertThat(m).containsEntry("jablona", true).containsEntry("httpJsonVm", true).containsEntry("honoTemplates", false)
                .containsEntry("uiHono", false).containsEntry("browserModule", "ui-browser");
    }

    @Test
    void command_shows_given_values_and_placeholders() {
        Choices.Partial p = new Choices.Partial();
        p.artifactId = "shop";
        p.kafka = true;
        p.htmxHono = false;
        assertThat(Choices.command("/d", p)).isEqualTo("tta /d --artifact-id shop --group-id <group-id>"
                + " --package <package> --kafka --[no-]avro --no-htmx-hono --[no-]hono-in-front --[no-]hono-behind --[no-]jablona --[no-]validation --[no-]openapi --[no-]playwright");
        assertThat(Choices.command("/d", States.allYes().toPartial())).isEqualTo("tta /d --artifact-id shop"
                + " --group-id org.acme --package org.acme.shop --kafka --no-avro --htmx-hono --validation --no-openapi --playwright");
    }

    @Test
    void openapi_goes_with_either_html_ui() {
        assertThat(new Choices("org.acme", "shop", "org.acme.shop", false, false, true, false, false, false, false, true, false).openapi()).isTrue();
        assertThat(new Choices("org.acme", "shop", "org.acme.shop", false, false, false, true, false, false, false, true, false).openapi()).isTrue();
        Choices.Partial p = States.shop(false, true, false, false).toPartial();
        p.openapi = true;
        assertThat(p.problems()).isEmpty();
    }

    @Test
    void steps_commit_messages_and_prefix_sequence() {
        Choices c = States.shop(true, false, true, false);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.KAFKA, Step.VALIDATION);
        assertThat(Step.chosen(c).stream().map(s -> s.commitMessage(c))).containsExactly(
                "Bare project shop (Quarkus 3.40.2.1, Java 25)", "Apply triptych architecture",
                "Add Kafka (inbound-kafka, outbound-kafka)", "Apply validation");
        assertThat(Step.chosen(c).stream().map(s -> States.name(Model.layers(c, s))))
                .containsExactly("bare", "triptych", "kafka", "kafka+validation");
    }

    @Test
    void hono_in_front_renders_the_shared_directories_and_its_own_layer() {
        Choices c = States.shop(false, false, true, true, false, true);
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
        assertThat(m).containsEntry("triptych", true).containsEntry("kafka", true).containsEntry("htmxHono", true)
                .containsEntry("validation", false).containsEntry("playwright", false)
                .containsEntry("pkgPath", "org/acme/shop")
                .containsEntry("scaffolderVersion", "1.0.0");
        assertThat(Model.model(States.shop(false, false, false, false), Step.BARE, "1").get("layers"))
                .isEqualTo(List.of("bare"));
    }

    @Test
    void steps_with_avro() {
        Choices c = States.shop(true, true, false, false, true, false, false);
        assertThat(Step.chosen(c)).containsExactly(Step.BARE, Step.TRIPTYCH, Step.KAFKA, Step.AVRO, Step.VALIDATION);
        assertThat(Step.AVRO.commitMessage(c)).isEqualTo("Add Avro (Apicurio Registry, external-inbound-kafka)");
        assertThat(Model.model(c, Step.KAFKA, "1")).containsEntry("kafka", true).containsEntry("avro", false);
        assertThat(Model.model(c, Step.AVRO, "1")).containsEntry("avro", true).containsEntry("validation", false);
    }

    @Test
    void there_are_65_states_with_distinct_names() {
        assertThat(States.all()).hasSize(65);
        assertThat(States.all().stream().map(States.State::name).distinct()).hasSize(65);
        assertThat(States.all().stream().map(States.State::name)).contains("kafka+avro", "kafka+avro+validation", "kafka+avro+openapi", "kafka+avro+validation+openapi");
    }
}
