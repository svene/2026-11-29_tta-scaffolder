package org.acme.shop.cross.htmlrender.infra;

import java.util.List;

/** The answer of a Page URL, {@code {page, parts}}: implemented by the features' {@code *UiPage} records. */
public interface UiPageEnvelope {

	/** The name of the page, a constant of the app's {@code UiPage}. */
	String page();

	/** The envelopes of the page's Component routes, each a {@link UiEnvelope}, in order. */
	List<Object> parts();
}
