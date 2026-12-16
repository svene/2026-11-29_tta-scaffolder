import {failed} from "./hx-hono";

declare const htmx: any;

/** One page as the browser needs it: its Page URL, its title, and the URLs of its Component routes, in order. */
export type PageTableEntry = {path: string; title: string; urls: readonly string[]};

/**
 * Registers the `page-table` htmx 4 extension, which fills the shell (index.html) from the Page table: the Menu
 * (`#menu`) with one link per page, `#app` with one placeholder per Component route of the page `location.pathname`
 * names, and the document title. Called once, by the esbuild entry app/main.ts.
 *
 * The server answers every Page URL with the same shell, so this runs for a document load, for a boosted Menu click
 * and for back and forward alike: each of them processes a new, empty `#app`.
 *
 * Gotchas:
 * - `htmx_before_process` runs before htmx looks for `hx-*` attributes and links to boost, so what it adds is
 *   processed like markup of the shell. Filled any later, the placeholders would not load and the links not be boosted.
 * - htmx pushes the URL before it swaps, so `location` already names the new page here.
 * - htmx processes what it swapped in one element at a time: `elt` is the `<body>`, or only one of its children. So the
 *   Menu and `#app` are looked up separately.
 * - After the swap htmx sets the title to the answer's `<title>`, which is the shell's. So `htmx_finally_swap` sets the
 *   page's again.
 */
export function registerPageTableExtension(pages: readonly PageTableEntry[]): void {
	const appTitle = document.title; // the shell's <title>, parsed before this script
	const currentPage = () => pages.find((page) => page.path === location.pathname);
	const setTitle = () => {
		const page = currentPage();
		document.title = page ? `${page.title} - ${appTitle}` : appTitle;
	};

	htmx.registerExtension("page-table", {
		htmx_before_process: (elt: Element) => {
			const menu = find(elt, "#menu");
			if (menu && !menu.hasChildNodes()) menu.append(...pages.map(menuLink));

			const app = find(elt, "#app");
			if (!app || app.hasChildNodes()) return;
			setTitle();
			const page = currentPage();
			if (page) {
				app.append(...page.urls.map(placeholder));
			} else {
				// The server answers the shell only for a Page URL, so its Page table is newer than this bundle's.
				failed(app, "This page is not available. Please reload.");
			}
		},

		htmx_finally_swap: () => {
			setTitle();
		},
	});
}

function find(elt: Element, selector: string): Element | null {
	return elt.matches(selector) ? elt : elt.querySelector(selector);
}

function menuLink(page: PageTableEntry): Element {
	const link = document.createElement("a");
	link.className = "navbar-item";
	link.href = page.path;
	link.textContent = page.title;
	return link;
}

/** Loads its Component route as soon as htmx processes it. */
function placeholder(url: string): Element {
	const div = document.createElement("div");
	div.setAttribute("hx-get", url);
	div.setAttribute("hx-trigger", "load");
	return div;
}
