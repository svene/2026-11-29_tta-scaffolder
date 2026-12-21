import {uiPages, type PlainCode, type UiPage, type UiRouteName} from "./inbound";

/**
 * One row of the Page table: a Page URL, its title (a Message code, translated per request), and the component routes
 * whose envelopes make up the page.
 */
export type PageEntry = {
	path: string;
	title: PlainCode;
	routes: readonly {name: UiRouteName; query?: string}[];
};

/**
 * The Page table, generated from the Java UiPage enum. `satisfies` checks it against the UiPage and UiRouteName unions,
 * and the title against the Message codes, so a page or a route renamed in Java, or a misspelt title, breaks
 * `tsc --noEmit` here. No Page URL or route name is written in ui-hono.
 */
export const pages = uiPages satisfies Record<UiPage, PageEntry>;

export const pageList: readonly PageEntry[] = Object.values(pages);

/**
 * The default page: the first entry of the Page table, by rule. The Front server answers `/` with a redirect to it;
 * the menu lists the pages in the table's order, so it is also the first menu entry.
 */
export const defaultPage = pageList[0];
