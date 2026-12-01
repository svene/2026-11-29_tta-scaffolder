package io.github.svene.ttascaffolder;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Templates use spec Mustache only: plain variables and sections over keys of the model. That rules
 * out JMustache extras ({@code -first}, {@code -last}, {@code -index}, {@code this}, dotted names),
 * triple mustaches, partials, delimiter changes and lambdas (the model holds no functions).
 */
class TemplateLintTest {

    static final Path TEMPLATES = Path.of("src/main/resources/templates");
    static final Pattern TAG = Pattern.compile("\\{\\{(.*?)}}");
    static final Pattern ALLOWED = Pattern.compile("[#^/]?([A-Za-z][A-Za-z0-9]*)");

    @Test
    void templates_use_only_spec_mustache_over_model_keys() throws IOException {
        Set<String> keys = Model.model(States.allYes(), "0").keySet();
        List<String> problems = new ArrayList<>();
        try (Stream<Path> s = Files.walk(TEMPLATES)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                String rel = TEMPLATES.relativize(p).toString();
                check(rel, rel + " (path)", keys, problems);
                if (rel.endsWith(".mustache")) check(Files.readString(p), rel, keys, problems);
            }
        }
        assertThat(problems).isEmpty();
    }

    @Test
    void model_values_are_plain_data() {
        Model.model(States.allYes(), "0").forEach((k, v) ->
                assertThat(v).as(k).isInstanceOfAny(String.class, Boolean.class, Integer.class, List.class));
    }

    private static void check(String text, String where, Set<String> keys, List<String> problems) {
        Matcher m = TAG.matcher(text);
        while (m.find()) {
            String tag = m.group(1);
            Matcher a = ALLOWED.matcher(tag);
            if (!a.matches()) problems.add(where + ": {{" + tag + "}} is not a plain variable or section");
            else if (!keys.contains(a.group(1))) problems.add(where + ": {{" + tag + "}} is not a model key");
        }
    }
}
