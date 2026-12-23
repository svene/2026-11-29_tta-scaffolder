package org.acme.shop.cross.htmlrender.app;

import org.acme.shop.cross.htmlrender.generated.Msg;
import org.acme.shop.cross.htmlrender.infra.UiPageCatalog;
import org.acme.shop.cross.htmlrender.infra.UiPageDefinition;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.function.Supplier;

/**
 * The Page table: every page with its Page URL and its title. The source of the names and URLs is the spec
 * (inbound-http-json-vm.yaml), the paths whose {@code GET} answers a page envelope; {@code UiPageTest} compares them
 * with these constants. The title is a Message of {@code en.json}, translated per request; a misspelt one does not
 * compile. The feature's {@code *UiReceiver} answers a Page URL, and {@code HtmlRenderFilter} makes HTML of the answer
 * for a browser.
 * <p>
 * The first constant is the default page: {@code /} answers a redirect to it. The constants are also the Menu, in this
 * order.
 */
public enum UiPage implements UiPageDefinition {
    Restaurant("/restaurant", Msg::reservationRestaurantTitle),
    Tables("/tables", Msg::reservationTablesTitle),
    Kitchen("/kitchen", Msg::orderKitchenTitle),
    ;

    private final String path;
    private final Supplier<String> title;

    UiPage(String path, Supplier<String> title) {
        this.path = path;
        this.title = title;
    }

    @Override
    public String path() {
        return path;
    }

    @Override
    public String title() {
        return title.get();
    }

    /** Hands every value to the infra side, which cannot name this enum. */
    @Singleton
    static class Catalog implements UiPageCatalog {

        @Override
        public List<UiPage> all() {
            return List.of(values());
        }
    }
}
