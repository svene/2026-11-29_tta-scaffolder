/**
 * Numbers and times as the templates show them. View models carry them as data (a number, an ISO 8601 instant); the
 * template says what to show, and these two format it.
 * The time zone is the one of the process that renders: the browser's, which is the user's, or, where a Node server
 * renders the pages, that server's (its `TZ`).
 */
const LANGUAGE = "en";

/** `1234` as "1,234". */
export const formatNumber = (n: number, options?: Intl.NumberFormatOptions): string =>
	new Intl.NumberFormat(LANGUAGE, options).format(n);

/** An ISO 8601 instant as a date, or, with `{timeStyle: "medium"}`, as a time of day, "7:04:12 PM". */
export const formatDate = (iso: string, options?: Intl.DateTimeFormatOptions): string =>
	new Intl.DateTimeFormat(LANGUAGE, options).format(new Date(iso));
