import type {PageEntry, PageName, PagePath, RedirectTarget} from "../infra/spec";

/**
 * The Page table: the title of every page and the order of the Menu. The title is a Message code, translated per
 * request. Which pages there are, their Page URLs and what each is made of is in the spec, as the page envelope its
 * `GET` answers.
 *
 * Typed against the spec (infra/spec.ts): a page of the spec without its entry, an entry that is no page of the spec or
 * has another path, a title that is no Message code of en.json, and a Page URL an Action redirects to (an `HX-Redirect`
 * enum) without its page each fail the type check.
 *
 * The first entry is the default page: Quarkus answers `/` with a redirect to it. Quarkus has the Page URLs in
 * UiPageUrls.java, and PageUrlsTest compares the two.
 */
export const pages = {
	Restaurant: {path: "/restaurant", title: "reservation.restaurant.title"},
	Tables: {path: "/tables", title: "reservation.tables.title"},
	Kitchen: {path: "/kitchen", title: "order.kitchen.title"},
} satisfies {[N in PageName]: PageEntry<N>} & Record<Exclude<RedirectTarget, PagePath>, never>;

export type PageUrl = PagePath;

/** A link to a page: `<a href="${pageUrl("/restaurant")}">`. */
export const pageUrl = <P extends PageUrl>(path: P) => path;
