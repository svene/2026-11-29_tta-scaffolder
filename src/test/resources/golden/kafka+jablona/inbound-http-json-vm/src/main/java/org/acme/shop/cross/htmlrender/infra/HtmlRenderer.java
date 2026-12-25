package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.jablona.Html;
import io.github.svene.tta.i18n.runtime.Texts;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import static io.github.svene.jablona.Html.each;

/** Makes HTML of the envelopes the Receivers answer. */
@Singleton
class HtmlRenderer {

	@Inject
	UiPageCatalog pages;

	@Inject
	UiRouteReceiver routes;

	@Inject
	Assets assets;

	/**
	 * A component's envelope gives its HTML; a page's gives the whole document, or with {@code fragment} its
	 * {@code <title>} and its parts. Runs inside {@link Texts#in}.
	 */
	Html render(Object envelope, boolean fragment) {
		if (envelope instanceof UiResponse component) return html(component);
		UiPageResponse response = (UiPageResponse) envelope;
		UiPageDefinition page = pages.all().stream().filter(p -> p.name().equals(response.page())).findFirst().orElseThrow();
		Html parts = each(response.parts(), this::html);
		return fragment ? Shell.fragment(page, parts) : Shell.document(assets, page, pages.all(), parts);
	}

	private Html html(UiResponse component) {
		return routes.component(component.route()).render(component.vm());
	}

}
