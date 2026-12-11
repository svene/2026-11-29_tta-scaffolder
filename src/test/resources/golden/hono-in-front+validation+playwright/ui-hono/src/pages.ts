import {uiPages, type UiPage, type UiRouteName} from "./inbound";

/** One row of the Page table: a Page URL, its title, and the component routes whose envelopes make up the page. */
export type PageEntry = {
	path: string;
	title: string;
	routes: readonly {name: UiRouteName; query?: string}[];
};

/**
 * The Page table, generated from the Java UiPage enum. `satisfies` checks it against the UiPage and UiRouteName unions,
 * so a page or a route renamed in Java breaks `tsc --noEmit` here. No Page URL or route name is written in ui-hono.
 */
export const pages = uiPages satisfies Record<UiPage, PageEntry>;

export const pageList: readonly PageEntry[] = Object.values(pages);
