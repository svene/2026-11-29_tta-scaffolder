import {html, raw} from "hono/html";
import {languageName, offered, shownLanguage, t} from "./inbound";
import type {PageEntry} from "./pages";

export type ShellOptions = {
	/** The asset version: every asset URL is /assets/<version>/..., cached for a year. */
	version: string;
	page: PageEntry | undefined;
	pages: readonly PageEntry[];
	/** HTML the Front server rendered itself (render() of the page's routes, or an error); never View model data. */
	fragment: string;
};

/**
 * The full HTML document of a Page URL: what a first load, a reload, a link opened in a new tab and htmx's history
 * restore (HX-Request-Type: full) get. A Menu click is boosted (hx-boost:inherited on the nav): htmx fetches the same
 * full document and swaps the whole <body>, so code that must run once belongs in <head> or the bundle, and an element
 * that must outlive navigation carries an id and hx-preserve (the push channel).
 *
 * The texts are in the User's language. The bundle has none of its own: `#error-banner` carries those it shows.
 *
 * htmx, its hx-sse extension, then the bundle: in this order and not deferred, so the extensions are registered before
 * htmx processes the page.
 */
export function shell(options: ShellOptions): string {
	const assets = `/assets/${options.version}`;
	return String(html`<!doctype html>
<html lang="${shownLanguage()}">
<head>
	<meta charset="utf-8">
	<meta name="viewport" content="width=device-width, initial-scale=1">
	<title>${pageTitle(options.page)}</title>
	<link rel="stylesheet" href="${assets}/css/bulma/1.0.4/bulma.min.css">
	<style>.input:user-invalid { border-color: var(--bulma-danger); }</style>
	<script src="${assets}/js/htmx/4.0.2/htmx.js"></script>
	<script src="${assets}/js/htmx/4.0.2/ext/hx-sse.js"></script>
	<script src="${assets}/js/front.js"></script>
</head>
<body hx-ext="front-errors, form-problems, sse, ui-events">
	<!-- The push channel (GET /ui-events, passed through to Quarkus): one per document. A boosted click or a history
	     restore swaps the whole body; id and hx-preserve keep this element, and so its stream, across the swap. The
	     ui-events extension fires each message as a UI event on body and ChannelOpened on every opening. -->
	<div id="ui-events-channel" hx-sse:connect="/ui-events" hx-ui-events hx-preserve hidden></div>
	<nav class="navbar" hx-boost:inherited="true">
		<div class="navbar-brand">
			<div id="app-name" class="navbar-item has-text-weight-bold">${t("app.name")}</div>
		</div>
		<div class="navbar-menu is-active">
			<div class="navbar-start">
				${options.pages.map((page) => html`<a class="navbar-item" href="${page.path}">${t(page.title)}</a>`)}
			</div>
			<div class="navbar-end">
				<div id="language" class="navbar-item">${languageSwitcher()}</div>
			</div>
		</div>
	</nav>
	<section class="section">
		<div class="container">
			<div id="error-banner" class="notification is-danger" role="alert" hidden
				data-forbidden="${t("common.error.forbidden")}"
				data-server="${t("common.error.server")}"
				data-request="${t("common.error.request")}"
				data-unexpected="${t("common.error.unexpected")}"></div>
			<main id="app">${raw(options.fragment)}</main>
		</div>
	</section>
</body>
</html>
`);
}

/**
 * One entry per language, named in that language; the browser bundle acts on a choice. `autocomplete="off"`: a browser
 * would otherwise put an earlier choice back over the language the page is in.
 */
function languageSwitcher() {
	return html`<div class="select"><select aria-label="${t("app.language")}" autocomplete="off">
		${offered().map((tag) => html`<option value="${tag}" ${tag === shownLanguage() ? "selected" : ""}>${languageName(tag)}</option>`)}
	</select></div>`;
}

/**
 * The document title of a page. A fragment answer starts with a <title> element holding it: htmx takes it out of the
 * fragment and sets document.title, so the title follows navigation and history.
 */
export function pageTitle(page: PageEntry | undefined): string {
	return page ? `${t(page.title)} - ${t("app.name")}` : t("app.name");
}

/** A page's fragment answer: its <title>, then the fragment. */
export function pageFragment(page: PageEntry, fragment: string): string {
	return String(html`<title>${pageTitle(page)}</title>`) + fragment;
}

/** The Front server's own error HTML. The message is the Front server's, never data from Quarkus. */
export function errorHtml(message: string): string {
	return String(html`<div class="notification is-danger" role="alert">${message}</div>`);
}
