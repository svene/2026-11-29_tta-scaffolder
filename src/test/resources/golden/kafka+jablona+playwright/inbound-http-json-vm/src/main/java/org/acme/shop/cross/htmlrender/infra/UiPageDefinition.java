package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.tta.i18n.runtime.Texts;

import java.util.List;

/**
 * A page of the Page table, as infra sees it: implemented by the app's {@code UiPage} enum, so infra never names it.
 * Quarkus answers a {@code GET} of {@link #path()} with the page's routes, in order: their envelopes as JSON, or the
 * HTML of their templates ({@link HtmlRenderFilter}). The first page of the table is the default page:
 * {@code /} answers a redirect to it.
 */
public interface UiPageDefinition {

    /** The constant's name: the {@code page} of the page envelope. */
    String name();

    /** The Page URL: a plain path, starting with {@code /}, never one of Quarkus's own ({@link PageTableCheck}). */
    String path();

    /** The page's title in the User's language, for the shell's {@code <title>} and the menu entry. Only inside {@link Texts#in}. */
    String title();

    /** The component routes whose envelopes make up the page, in order. */
    List<PageRoute> routes();
}
