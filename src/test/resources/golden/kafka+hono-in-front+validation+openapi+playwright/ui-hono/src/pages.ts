import {pages, type PageEntry} from "./inbound";

/** One row of the Page table: a Page URL, its title, and the component routes whose envelopes make up the page. */
export type Page = PageEntry & {path: string};

/**
 * The Page table of inbound-http-json-vm (app/pages.ts), typed there against the spec, as a list. No Page URL or route
 * name is written in ui-hono.
 */
export const pageList: readonly Page[] = Object.entries(pages).map(([path, page]) => ({path, ...page}));
