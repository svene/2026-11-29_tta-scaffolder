package org.acme.shop.cross.htmlrender.infra;

import java.util.List;

/** The Page URLs, the default page first. One bean, provided by the app: {@link HtmlRenderFilter} cannot name its pages. */
public interface PageUrls {

    List<String> all();
}
