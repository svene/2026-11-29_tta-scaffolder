package org.acme.shop.cross.htmlrender.app;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.parser.OpenAPIV3Parser;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/** The Page table against the spec, which has the pages: their names, their URLs and what redirects to them. */
class UiPageTest {

    private static final String REF_PREFIX = "#/components/schemas/";

    private final OpenAPI spec = new OpenAPIV3Parser().read("src/main/openapi/inbound-http-json-vm.yaml");

    /** A page missing here is never rendered and not in the Menu, and one too many is a 404. */
    @Test
    void theTableHasTheSpecsPages() {
        Map<String, String> pages = new TreeMap<>();
        spec.getPaths().forEach((path, item) -> {
            String page = pageOf(item.getGet());
            if (page != null) pages.put(path, page);
        });
        assertThat(pages).as("paths of the spec whose GET answers a page envelope").isNotEmpty();
        Map<String, String> table = new TreeMap<>();
        for (UiPage page : UiPage.values()) table.put(page.path(), page.name());
        assertThat(table).as("UiPage against the pages of the spec").isEqualTo(pages);
        assertThat(UiPage.values()).as("two pages of UiPage share a path").hasSameSizeAs(table.keySet());
    }

    /** An Action that redirects elsewhere leaves the User on an error page. */
    @Test
    void everyRedirectNamesAPage() {
        Set<String> targets = new TreeSet<>();
        spec.getPaths().values().forEach(item -> item.readOperations().forEach(operation ->
            operation.getResponses().values().forEach(response -> {
                Header redirect = response.getHeaders() == null ? null : response.getHeaders().get("HX-Redirect");
                if (redirect == null) return;
                assertThat(redirect.getSchema().getEnum()).as(operation.getOperationId() + ": the enum of HX-Redirect").isNotEmpty();
                redirect.getSchema().getEnum().forEach(target -> targets.add(String.valueOf(target)));
            })));
        for (UiPage page : UiPage.values()) targets.remove(page.path());
        assertThat(targets).as("HX-Redirect targets of the spec that are no page of UiPage").isEmpty();
    }

    /** The name of the page whose envelope the operation answers, an object whose property {@code page} is a {@code const}; else null. */
    private String pageOf(Operation get) {
        ApiResponse ok = get == null ? null : get.getResponses().get("200");
        if (ok == null || ok.getContent() == null || !ok.getContent().containsKey("application/json")) return null;
        Schema<?> schema = ok.getContent().get("application/json").getSchema();
        if (schema.get$ref() != null) schema = spec.getComponents().getSchemas().get(schema.get$ref().substring(REF_PREFIX.length()));
        Schema<?> page = schema.getProperties() == null ? null : (Schema<?>) schema.getProperties().get("page");
        return page == null || page.getConst() == null ? null : String.valueOf(page.getConst());
    }
}
