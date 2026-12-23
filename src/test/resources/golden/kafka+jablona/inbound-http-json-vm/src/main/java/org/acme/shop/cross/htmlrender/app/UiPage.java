package org.acme.shop.cross.htmlrender.app;

import org.acme.shop.cross.htmlrender.generated.Msg;
import org.acme.shop.cross.htmlrender.infra.PageRoute;
import org.acme.shop.cross.htmlrender.infra.PageTableCheck;
import org.acme.shop.cross.htmlrender.infra.UiPageCatalog;
import org.acme.shop.cross.htmlrender.infra.UiPageDefinition;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.function.Supplier;

/**
 * The Page table: every Page URL, with the page's title and the component routes, with their queries, whose envelopes
 * make up the page, in order. The title is a Message of {@code en.json}, translated per request. {@code UiPageReceiver}
 * answers each Page URL with the page's envelopes, and {@code HtmlRenderFilter} makes HTML of them for a browser. A Page
 * URL is a plain path, never {@code /uiroute/...}; it may share its path with an Action ({@code GET} page, {@code POST}
 * Action); {@code /tables} and the Actions {@code /tables/{n}/leave} and {@code /tables/{n}/orders} differ in method and
 * in depth, so the page never captures them.
 * <p>
 * The first constant is the default page: {@code /} answers a redirect to it. The constants are also the Menu, in this
 * order.
 * <p>
 * A page naming an unknown route or Message does not compile; {@link PageTableCheck} fails the boot when a page names a
 * route no source serves, or two pages share a path.
 */
public enum UiPage implements UiPageDefinition {
    Restaurant("/restaurant", Msg::reservationRestaurantTitle, PageRoute.of(UiRouteName.RestaurantPage)),
    Tables("/tables", Msg::reservationTablesTitle, PageRoute.of(UiRouteName.TablesPage)),
    Kitchen("/kitchen", Msg::orderKitchenTitle, PageRoute.of(UiRouteName.KitchenPage)),
    ;

    private final String path;
    private final Supplier<String> title;
    private final List<PageRoute> routes;

    UiPage(String path, Supplier<String> title, PageRoute... routes) {
        this.path = path;
        this.title = title;
        this.routes = List.of(routes);
    }

    @Override
    public String path() {
        return path;
    }

    @Override
    public String title() {
        return title.get();
    }

    @Override
    public List<PageRoute> routes() {
        return routes;
    }

    /** Hands every value to the infra side ({@link PageTableCheck}), which cannot name this enum. */
    @Singleton
    static class Catalog implements UiPageCatalog {

        @Override
        public List<UiPage> all() {
            return List.of(values());
        }
    }
}
