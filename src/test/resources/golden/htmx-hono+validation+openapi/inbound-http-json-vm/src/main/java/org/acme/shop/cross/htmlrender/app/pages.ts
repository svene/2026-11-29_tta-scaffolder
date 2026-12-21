import type {PageEntry, PagePath, RedirectTarget} from "../infra/spec";

/**
 * The Page table: every Page URL, with the page's title and the Component routes, with their queries, whose envelopes
 * make up the page, in order. Quarkus (PageReceiver) answers each with the shell, which the browser fills from this
 * table (infra/page-table.ts). A Page URL is a plain path, never `/uiroute/...`; it may share its path with an Action
 * (`GET` page, `POST` Action).
 *
 * Typed against the spec (infra/spec.ts): a Page URL of the spec without its entry, an entry that is no Page URL of the
 * spec, a page naming an unknown route, a route without its required query or with an unknown query parameter, a title
 * that is no Message code of en.json, and a Page URL an Action redirects to (an `HX-Redirect` enum) without its page
 * each fail the type check. Two pages with the same path are a duplicate key, also a type error.
 *
 * The first entry is the default page: `/` answers a redirect to it. The entries are also the Menu, in this order.
 */
export const pages = {
	"/restaurant": {title: "reservation.restaurant.title", routes: [{name: "RestaurantPage"}]},
	"/tables": {title: "reservation.tables.title", routes: [{name: "TablesPage"}]},
	"/kitchen": {title: "order.kitchen.title", routes: [{name: "KitchenPage"}]},
} satisfies Record<PagePath, PageEntry> & Record<Exclude<RedirectTarget, PagePath>, never>;

export type PageUrl = keyof typeof pages;

/** A link to a page: `<a href="${pageUrl("/restaurant")}">`. */
export const pageUrl = <P extends PageUrl>(path: P) => path;
