package org.acme.shop.cross.htmlrender.app;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.parser.OpenAPIV3Parser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** The route names, and the URLs the templates make of them, against the {@code /uiroute/} paths of the spec. */
class UiRouteNameTest {

    private static final String PREFIX = "/uiroute/";
    /** {@code UiRouteName.OrderForm.url(vm.table())}: the name, and whether there is an argument. */
    private static final Pattern URL = Pattern.compile("UiRouteName\\.(\\w+)\\.url\\(\\s*(\\))?");

    /** Per route of the spec, the names of its query parameters. */
    private final Map<String, List<String>> routes = routes();

    /** A route missing here has no URL for the templates, and one too many is a 404. */
    @Test
    void theNamesAreTheSpecsRoutes() {
        assertThat(Stream.of(UiRouteName.values()).map(UiRouteName::name)).as("UiRouteName against the " + PREFIX + " paths of the spec")
            .containsExactlyInAnyOrderElementsOf(routes.keySet());
    }

    /** {@code url(id)} writes the parameter {@code id}; under another name the Receiver would not see it. */
    @Test
    void aRouteHasNoParameterButId() {
        routes.forEach((route, parameters) -> assertThat(parameters)
            .as("query parameters of " + PREFIX + route + "; for another one than id, give UiRouteName a method that writes it")
            .isSubsetOf("id"));
    }

    /** {@code url()} of a route that needs an id is a 404 in the browser. */
    @Test
    void theTemplatesGiveAnIdWhereTheSpecHasOne() throws IOException {
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".jablona")).toList()) {
                URL.matcher(Files.readString(file)).results().forEach(call -> {
                    boolean id = call.group(2) == null;
                    if (id != routes.getOrDefault(call.group(1), List.of()).contains("id")) {
                        problems.add(file.getFileName() + ": UiRouteName." + call.group(1) + (id ? ".url(id), but the route has no id" : ".url(), but the route needs an id"));
                    }
                });
            }
        }
        assertThat(problems).as("route URLs of the templates against the spec").isEmpty();
    }

    private static Map<String, List<String>> routes() {
        Map<String, List<String>> routes = new TreeMap<>();
        new OpenAPIV3Parser().read("src/main/openapi/inbound-http-json-vm.yaml").getPaths().forEach((path, item) -> {
            if (path.startsWith(PREFIX)) routes.put(path.substring(PREFIX.length()), parameters(item.getGet()));
        });
        return routes;
    }

    private static List<String> parameters(Operation get) {
        return get.getParameters() == null ? List.of()
            : get.getParameters().stream().filter(parameter -> "query".equals(parameter.getIn())).map(Parameter::getName).toList();
    }
}
