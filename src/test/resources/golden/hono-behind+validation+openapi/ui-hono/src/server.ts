import {Hono} from "hono";
import {contextStorage} from "hono/context-storage";
import {serve, type ServerType} from "@hono/node-server";
import type {Catalogs} from "./catalogs";
import {render, routes, translate, useCatalogs, withText} from "./inbound";
import {findLanguage, requestLanguage, type Env} from "./language";
import {pageList, pages} from "./pages";
import {pageFragment, shell} from "./shell";

export type RenderOptions = {
	/** The asset version: Quarkus serves the assets under /assets/<version>/. */
	version: string;
	/** Every text the Render server shows; their languages are the ones it offers. */
	catalogs: Catalogs;
	/** Dev only: changes when the server restarts or the browser bundle is rebuilt. */
	devId?: () => string;
};

type Envelope = {route: string; vm: unknown};
/** What Quarkus sends: a page's envelope or a component's, as its Receiver answered it. */
type RenderRequest = {fragment: boolean; envelope: Envelope | {page: string; parts: Envelope[]}};

/**
 * The Render server: envelopes in, HTML out. Quarkus is its only caller; it never calls Quarkus and gets no credentials.
 * Of the User's request it sees the `lang` cookie and Accept-Language, which decide the language.
 *
 * - `POST /render`: a component's envelope gives its HTML; a page's gives the shell, or with `fragment` the page's
 *   <title> and its parts.
 * - `POST /problem-text`: problem details, with their texts in the User's language (infra/problem-text.ts).
 * - `GET /health`: it runs.
 *
 * Any failure is a 500 without details: Quarkus logs it and answers the User.
 */
export function createApp(options: RenderOptions): Hono<Env> {
	useCatalogs(options.catalogs, requestLanguage);
	const app = new Hono<Env>();
	app.get("/health", (c) => c.json({version: options.version, devId: options.devId?.()}));
	app.use(contextStorage(), findLanguage([...options.catalogs.keys()]));

	app.post("/render", async (c) => {
		const {fragment, envelope} = await c.req.json<RenderRequest>();
		const html = ("page" in envelope ? envelope.parts : [envelope]).map(({route, vm}) => {
			if (!Object.hasOwn(routes, route)) throw new Error(`No template for route ${route}`);
			return render(routes, route, vm);
		}).join("");
		if (!("page" in envelope)) return c.html(html);
		const name = envelope.page;
		if (!Object.hasOwn(pages, name)) throw new Error(`No page ${name}`);
		const page = pages[name as keyof typeof pages];
		return c.html(fragment ? pageFragment(page, html) : shell({version: options.version, page, pages: pageList, fragment: html}));
	});

	app.post("/problem-text", async (c) =>
		c.body(withText(await c.req.text(), translate), 200, {"Content-Type": "application/problem+json"}));

	app.onError((e, c) => {
		console.error("Rendering failed", e);
		return c.text("Rendering failed", 500);
	});
	return app;
}

/** Starts the Render server on Node. */
export function serveRender(options: RenderOptions & {port: number; hostname?: string}): ServerType {
	return serve({fetch: createApp(options).fetch, port: options.port, hostname: options.hostname});
}
