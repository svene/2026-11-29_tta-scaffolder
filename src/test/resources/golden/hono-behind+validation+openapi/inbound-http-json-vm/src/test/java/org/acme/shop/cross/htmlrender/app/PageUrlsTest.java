package org.acme.shop.cross.htmlrender.app;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.parser.OpenAPIV3Parser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** The Java list of Page URLs against its two neighbours: the spec, which has the pages, and pages.ts, which has their order. */
class PageUrlsTest {

    private static final Path SPEC = Path.of("src/main/openapi/inbound-http-json-vm.yaml");
    private static final Path PAGE_TABLE = Path.of("src/main/java/org/acme/shop/cross/htmlrender/app/pages.ts");
    private static final Pattern PAGE_PATH = Pattern.compile("(?m)^\\s*\\w+\\s*:\\s*\\{\\s*path\\s*:\\s*\"(/[^\"]*)\"");
    private static final String REF_PREFIX = "#/components/schemas/";

    /** A page missing here is never rendered, and one too many is a 404. */
    @Test
    void theListHasTheSpecsPages() {
        OpenAPI spec = new OpenAPIV3Parser().read(SPEC.toString());
        Set<String> pages = new TreeSet<>();
        spec.getPaths().forEach((path, item) -> {
            if (answersAPageEnvelope(spec, item.getGet())) pages.add(path);
        });
        assertThat(pages).as("paths of the spec whose GET answers a page envelope").isNotEmpty();
        assertThat(UiPageUrls.ALL).as("UiPageUrls against the pages of the spec").containsExactlyInAnyOrderElementsOf(pages);
    }

    /** Else {@code /} leads to another page than the Menu's first. */
    @Test
    void theDefaultPageIsTheFirstOfThePageTable() throws IOException {
        Matcher page = PAGE_PATH.matcher(Files.readString(PAGE_TABLE));
        assertThat(page.find()).as("a page in " + PAGE_TABLE).isTrue();
        assertThat(UiPageUrls.ALL.getFirst()).as("the first of UiPageUrls against the first of pages.ts").isEqualTo(page.group(1));
    }

    /** A page envelope is an object whose property {@code page} is a {@code const}. */
    private static boolean answersAPageEnvelope(OpenAPI spec, Operation get) {
        ApiResponse ok = get == null ? null : get.getResponses().get("200");
        if (ok == null || ok.getContent() == null || !ok.getContent().containsKey("application/json")) return false;
        Schema<?> schema = ok.getContent().get("application/json").getSchema();
        if (schema.get$ref() != null) schema = spec.getComponents().getSchemas().get(schema.get$ref().substring(REF_PREFIX.length()));
        Schema<?> page = schema.getProperties() == null ? null : (Schema<?>) schema.getProperties().get("page");
        return page != null && page.getConst() != null;
    }
}
