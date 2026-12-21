import {pages, type PageEntry} from "./inbound";

/**
 * One row of the Page table: a Page URL, its title (a Message code, translated per request), and the component routes
 * whose envelopes make up the page.
 */
export type Page = PageEntry & {path: string};

/**
 * The Page table of inbound-http-json-vm (app/pages.ts), typed there against the spec, as a list. No Page URL or route
 * name is written in ui-hono.
 */
export const pageList: readonly Page[] = Object.entries(pages).map(([path, page]) => ({path, ...page}));

/**
 * The default page: the first entry of the Page table, by rule. The Front server answers `/` with a redirect to it;
 * the menu lists the pages in the table's order, so it is also the first menu entry.
 */
export const defaultPage = pageList[0];
