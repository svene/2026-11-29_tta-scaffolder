package org.acme.shop.cross.htmlrender.infra;

import java.util.Collection;

/** Every page of the Page table: one bean, provided by the app next to its {@code UiPage} enum. */
public interface UiPageCatalog {

    Collection<? extends UiPageDefinition> all();
}
