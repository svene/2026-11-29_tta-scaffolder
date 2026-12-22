package org.acme.shop.cross.htmlrender.infra;

import java.util.List;

/**
 * A page of the Page table, as infra sees it: implemented by the app's {@code UiPage} enum, so infra never names it.
 * Quarkus answers a {@code GET} of {@link #path()} with the page's routes, in order: their envelopes as JSON, or the
 * HTML the Render server makes of them ({@link HtmlRenderFilter}). The first page of the table is the default page:
 * {@code /} answers a redirect to it.
 */
public interface UiPageDefinition {

    /** The constant's name: the key of the generated TypeScript table and a member of the {@code UiPage} union. */
    String name();

    /** The Page URL: a plain path, starting with {@code /}, never one of Quarkus's own ({@link PageTableCheck}). */
    String path();

    /**
     * The page's title, a Message code of {@code en.json} without parameters, {@code "reservation.tables.title"}: the
     * Render server translates it into the shell's {@code <title>} and the text of its menu entry, per request.
     */
    String title();

    /** The component routes whose envelopes make up the page, in order. */
    List<PageRoute> routes();
}
