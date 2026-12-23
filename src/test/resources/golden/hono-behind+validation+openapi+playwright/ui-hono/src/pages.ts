import {pages, type PageEntry} from "./inbound";

/** One row of the Page table: a Page URL and its title (a Message code, translated per request). */
export type Page = PageEntry;

/**
 * The Page table of inbound-http-json-vm (app/pages.ts), typed there against the spec, as a list. No Page URL or route
 * name is written in ui-hono. `pages` has each page under its name, the `page` of its envelope.
 */
export const pageList: readonly Page[] = Object.values(pages);

export {pages};
