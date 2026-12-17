package org.acme.shop.cross.htmlrender;

import org.acme.shop.cross.contract.InvalidInput;
import io.quarkus.test.junit.QuarkusTest;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.parser.OpenAPIV3Parser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pages: every Page URL answers the shell, an unknown path is a 404, and {@code /} redirects to the default page.
 * The Page URLs come from the spec, the paths whose {@code GET} answers {@code text/html}, so a new page is covered
 * without a change here.
 */
@QuarkusTest
class PagesTest {

    private static final String SHELL_MARK = "<main id=\"app\"";

    static List<String> pageUrls() throws IOException {
        String resource = "META-INF/resources/openapi/inbound-http-json-vm.yaml";
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(resource)) {
            String yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            List<String> pages = new OpenAPIV3Parser().readContents(yaml).getOpenAPI().getPaths().entrySet().stream()
                .filter(path -> answersHtml(path.getValue().getGet()))
                .map(Map.Entry::getKey)
                .toList();
            assertFalse(pages.isEmpty(), "no path of the spec answers a GET with text/html");
            return pages;
        }
    }

    private static boolean answersHtml(Operation get) {
        ApiResponse ok = get == null ? null : get.getResponses().get("200");
        return ok != null && ok.getContent() != null && ok.getContent().containsKey("text/html");
    }

    /** The first entry of the Page table, read as text: the table exists only in TypeScript. */
    private static String defaultPage() throws IOException {
        Path table = Path.of("").toAbsolutePath().getParent()
            .resolve("inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/app/pages.ts");
        Matcher entry = Pattern.compile("(?m)^\\s*\"(/[^\"]*)\"\\s*:\\s*\\{").matcher(Files.readString(table));
        assertTrue(entry.find(), "no page in " + table);
        return entry.group(1);
    }

    @ParameterizedTest
    @MethodSource("pageUrls")
    void pageUrl_answersTheShell(String url) {
        given().accept("text/html")
            .when().get(url)
            .then().statusCode(200)
            .contentType("text/html")
            .header("Cache-Control", is("no-cache"))
            .body(containsString(SHELL_MARK));
    }

    /** A Page URL has one answer: htmx's own requests get the shell too, never an envelope or a fragment. */
    @ParameterizedTest
    @MethodSource("pageUrls")
    void pageUrl_answersTheShell_whateverTheHtmxHeaders(String url) {
        for (Map<String, String> headers : List.of(
            Map.of("HX-Request", "true"),
            Map.of("HX-Request", "true", "HX-Request-Type", "partial"),
            Map.of("HX-Request", "true", "HX-Request-Type", "full"))) {
            given().headers(headers)
                .when().get(url)
                .then().statusCode(200)
                .contentType("text/html")
                .body(containsString(SHELL_MARK));
        }
    }

    @Test
    @InvalidInput
    void unknownPath_isNotFound() {
        given().accept("text/html")
            .when().get("/no-such-page")
            .then().statusCode(404);
    }

    @Test
    void root_redirectsToTheDefaultPage() throws IOException {
        given().redirects().follow(false)
            .when().get("/")
            .then().statusCode(302)
            .header("Location", is(defaultPage()));
    }
}
