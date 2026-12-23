package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.jablona.Html;

/**
 * The answer of a Component route, {@code {route, vm}}: implemented by the features' {@code *Envelope} records. As JSON
 * it is the record's components; {@link HtmlRenderFilter} calls {@link #render()} for a caller that wants HTML.
 */
public interface UiEnvelope {

	/** The route's template, applied to the envelope's view model: the compiler checks that they fit. */
	Html render();
}
