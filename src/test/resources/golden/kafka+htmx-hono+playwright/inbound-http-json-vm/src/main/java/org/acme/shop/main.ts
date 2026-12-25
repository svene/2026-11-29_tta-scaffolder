import {registerFormProblemsExtension} from "./cross/htmlrender/infra/form-problems";
import {registerHonoExtension} from "./cross/htmlrender/infra/hx-hono";
import {registerUiEventsExtension} from "./cross/htmlrender/infra/hx-ui-events";
import {t} from "./cross/htmlrender/infra/i18n";
import {registerPageTableExtension} from "./cross/htmlrender/infra/page-table";
import {nameUrl} from "./cross/htmlrender/app/api";
import {PageEntry, pages} from "./cross/htmlrender/app/pages";
import {routes} from "./routes";

/**
 * The esbuild entry: registers the `hono` htmx extension with this app's routes, then `form-problems`, which shows a
 * form's problem details on its fields once `hono` has stopped their swap, `ui-events`, which turns the push
 * channel's messages (hx-sse) into UI events on the body, and `page-table`, which fills the shell with the Menu, the
 * language switcher and the page of the URL. Like routes.ts it lies outside the slices.
 *
 * This bundle runs once per document: a boosted click, back and forward swap the body and do not run it again. So code
 * that must run once belongs here or in the shell's <head>, never in a script inside <body>.
 */
registerHonoExtension(routes);
registerFormProblemsExtension(() => t("common.error.request"));
registerUiEventsExtension();
registerPageTableExtension(Object.values<PageEntry>(pages).map(({path, title, routes}) => ({
	path,
	title,
	urls: routes.map(({name, query}) => nameUrl(name) + (query ? `?${query}` : "")),
})));
