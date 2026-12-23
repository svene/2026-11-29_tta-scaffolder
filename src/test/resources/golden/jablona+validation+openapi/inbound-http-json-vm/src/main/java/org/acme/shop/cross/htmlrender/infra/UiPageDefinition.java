package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.tta.i18n.runtime.Texts;

/**
 * A page of the Page table, as infra sees it: implemented by the app's {@code UiPage} enum, so infra never names it.
 * The first page of the table is the default page: {@code /} answers a redirect to it.
 */
public interface UiPageDefinition {

    /** The constant's name: the {@code page} of the page envelope. */
    String name();

    /** The Page URL, a path of the spec. */
    String path();

    /** The page's title in the User's language, for the shell's {@code <title>} and the menu entry. Only inside {@link Texts#in}. */
    String title();
}
