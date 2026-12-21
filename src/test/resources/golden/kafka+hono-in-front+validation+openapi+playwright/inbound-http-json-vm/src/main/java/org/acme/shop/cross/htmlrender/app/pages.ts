import type {PageEntry, RedirectTarget} from "../infra/spec";

/**
 * The Page table: every Page URL the Front server (ui-hono) answers, with the page's title and the Component routes,
 * with their queries, whose envelopes make up the page, in order. The title is a Message code, translated per request. A Page URL is a plain path, never `/uiroute/...`; it
 * may share its path with an Action (`GET` page, `POST` Action).
 *
 * Typed against the spec (infra/spec.ts): a page naming an unknown route, a route without its required query or with
 * an unknown query parameter, a title that is no Message code of en.json, and a Page URL an Action redirects to (an
 * `HX-Redirect` enum) without its page each fail the type check. Two pages with the same path are a duplicate key,
 * also a type error.
 *
 * The first entry is the default page: the Front server answers `/` with a redirect to it. The entries are also the
 * Front server's menu, in this order.
 */
export const pages = {
	"/restaurant": {title: "reservation.restaurant.title", routes: [{name: "RestaurantPage"}]},
	"/tables": {title: "reservation.tables.title", routes: [{name: "TablesPage"}]},
	"/kitchen": {title: "order.kitchen.title", routes: [{name: "KitchenPage"}]},
} satisfies Record<string, PageEntry> & Record<RedirectTarget, PageEntry>;

export type PageUrl = keyof typeof pages;

/** A link to a page: `<a href="${pageUrl("/restaurant")}">`. */
export const pageUrl = <P extends PageUrl>(path: P) => path;
