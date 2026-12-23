package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.jablona.Html;
import io.github.svene.tta.i18n.runtime.Texts;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import static io.github.svene.jablona.Html.each;

/** Makes HTML of the envelopes the Receivers answer. */
@Singleton
class HtmlRenderer {

	/** The build of ui-browser writes it: every asset URL is {@code /assets/<version>/...}, cached for a year. */
	private static final String ASSET_VERSION = "htmlrender/asset-version.txt";

	@Inject
	UiPageCatalog pages;

	@Inject
	UiRouteReceiver routes;

	private final String assets = "/assets/" + assetVersion();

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

	private static String assetVersion() {
		try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(ASSET_VERSION)) {
			if (in == null) throw new IllegalStateException("no " + ASSET_VERSION + ": build ui-browser, whose dist/web app-server packages");
			return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
