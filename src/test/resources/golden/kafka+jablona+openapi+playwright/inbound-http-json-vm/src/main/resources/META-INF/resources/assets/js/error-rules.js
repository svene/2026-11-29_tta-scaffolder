/**
 * The `front-errors` htmx 4 extension: what the browser does with an answer that is not a fragment to swap.
 *
 * - 401: neither swapped nor pushed; the browser loads the requested URL as a full page (a GET of a Page URL), else
 *   reloads the current page, so the server's answer to an unauthenticated full page (a login redirect, say) applies.
 * - 403: neither swapped nor pushed; the error banner says so.
 * - Problem details of a form (invalid input, a Business rule): neither swapped nor pushed; form-problems shows them.
 * - Any other 4xx or 5xx: neither swapped nor pushed; the error banner shows a generic text.
 * - An Action (any verb but GET) asks for problem details too: its Contract produces nothing else.
 *
 * Gotchas:
 * - htmx 4 extensions are global: these hooks run for every request, whatever `hx-ext` says.
 * - htmx 4 updates the history even when the swap is "none" (noSwap). So a failed navigation clears the push and
 *   replace of the request, or its URL would be pushed with the old content.
 * - Never `return false` from a hook: htmx would skip the other extensions' hooks (form-problems' among them).
 */
(() => {
	htmx.registerExtension("front-errors", {
		init: () => {
			htmx.config.noSwap = [...htmx.config.noSwap, "4xx", "5xx"];
		},

		// htmx 4 asks for text/html. An Action's Contract, generated from the spec, produces only problem details
		// (its 204 has no body), and Quarkus answers 406 to an Accept that does not allow them.
		htmx_config_request: (_elt, detail) => {
			const request = detail.ctx.request;
			if (String(request.method ?? "GET").toUpperCase() !== "GET") {
				request.headers["Accept"] = "text/html, application/problem+json";
			}
		},

		htmx_after_request: (elt, detail) => {
			const ctx = detail.ctx;
			const status = ctx.response?.status ?? 0;
			if (status < 400) {
				succeeded(elt);
				return;
			}
			noSwapNoPush(ctx);
			if (status === 401) {
				loadAsFullPage(ctx);
				return;
			}
			if (status === 403) {
				failed(elt, errorText("forbidden"));
				return;
			}
			if (status >= 500) {
				failed(elt, `${errorText("server")} (${status})`);
				return;
			}
			const contentType = ctx.response?.headers?.get?.("content-type") ?? "";
			// A form's problem details are its Action's answer: form-problems shows them, the form did not fail.
			if (contentType.includes("application/problem+json") && elt instanceof HTMLFormElement) {
				succeeded(elt);
				return;
			}
			failed(elt, `${errorText("request")} (${status})`);
		},

		// The server is unreachable, or a hook threw.
		htmx_error: (elt) => {
			failed(elt, errorText("unexpected"));
		},
	});

	/**
	 * A text in the User's language. The server translates them: the shell carries them as `data-` attributes of
	 * `#error-banner` (forbidden, server, request, unexpected). Read at each use: a boosted navigation replaces the
	 * whole body.
	 */
	function errorText(name) {
		return document.getElementById("error-banner")?.dataset[name] ?? "";
	}

	/** Stops the swap and the history update: "false" rather than null, which a boosted element would turn into a push. */
	function noSwapNoPush(ctx) {
		ctx.swap = "none";
		ctx.push = "false";
		ctx.replace = "false";
		if (ctx.hx) {
			ctx.hx.pushurl = null;
			ctx.hx.replaceurl = null;
		}
	}

	/**
	 * A GET of a Page URL loads that URL as a full page; anything else (a component's /uiroute/ URL, which is no page, or
	 * an Action) reloads the current page.
	 */
	function loadAsFullPage(ctx) {
		const method = String(ctx.request?.method ?? "GET").toUpperCase();
		const url = new URL(String(ctx.request?.action ?? location.href), location.href);
		if (method === "GET" && url.origin === location.origin && !url.pathname.startsWith("/uiroute/")) {
			location.assign(url.href);
		} else {
			location.reload();
		}
	}

	/*
	 * `#error-banner` (the shell) is shown while the last request of some element still in the page failed. Tracked per
	 * element, not per request: one event can start several requests, in any order, and one succeeding must not hide
	 * another's failure. An element swapped out no longer counts.
	 */
	const failedElements = new Set();

	function failed(elt, message) {
		failedElements.add(elt);
		const banner = document.getElementById("error-banner");
		if (!banner) return;
		banner.textContent = message;
		banner.hidden = false;
	}

	function succeeded(elt) {
		failedElements.delete(elt);
		for (const e of failedElements) if (!e.isConnected) failedElements.delete(e);
		const banner = document.getElementById("error-banner");
		if (banner && failedElements.size === 0) banner.hidden = true;
	}
})();
