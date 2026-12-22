import {BlockList, isIP} from "node:net";
import {Hono, type Context} from "hono";
import {contextStorage} from "hono/context-storage";
import type {ContentfulStatusCode, StatusCode} from "hono/utils/http-status";
import {serve, type ServerType} from "@hono/node-server";
import {serveStatic} from "@hono/node-server/serve-static";
import {getConnInfo} from "@hono/node-server/conninfo";
import type {Catalogs} from "./catalogs";
import {render, routes, t, translate, useCatalogs, withText} from "./inbound";
import {findLanguage, requestLanguage, type Env} from "./language";
import {defaultPage, pageList} from "./pages";
import {errorHtml, pageFragment, shell} from "./shell";

/**
 * The dev profile's live reload: the id changes when the server restarts or the browser bundle is rebuilt. The Front
 * server adds it to the passing `/ui-events` stream as the UI event `DevReload`, on connect and on each change.
 */
export type DevReload = {
	id: () => string;
	onChange: (listener: () => void) => () => void;
};

export type FrontOptions = {
	/** Quarkus, e.g. http://127.0.0.1:8080. Every request the Front server does not answer itself goes there verbatim. */
	upstream: string;
	/**
	 * The proxies in front of the Front server, such as an Ingress that ends TLS: addresses or CIDR ranges, separated by
	 * commas. Only from them are X-Forwarded-Proto and -For believed. Default: nobody.
	 */
	trustedProxies?: string;
	/** The asset version: assets are served under /assets/<version>/ only. */
	version: string;
	/** The directory with css/, js/ and the bundle (js/front.js). */
	assetsDir: string;
	/** true: assets are cached for a year (a new version is a new URL). false (dev): revalidated on every load. */
	immutable: boolean;
	/** Every text the Front server shows; their languages are the ones it offers. */
	catalogs: Catalogs;
	devReload?: DevReload;
};

/** Request headers that describe one hop, not the request: never forwarded. */
const HOP_REQUEST_HEADERS = ["host", "connection", "keep-alive", "transfer-encoding", "upgrade", "proxy-connection", "te", "forwarded"];
/** Answer headers fetch() has already acted on (it decodes the body and re-frames it): never copied. */
const HOP_ANSWER_HEADERS = ["connection", "keep-alive", "transfer-encoding", "content-encoding", "content-length", "set-cookie"];
/** An envelope is fetched afresh for the Front server: a 304 would leave nothing to render. */
const CONDITIONAL_HEADERS = ["if-none-match", "if-modified-since", "if-match", "if-unmodified-since", "if-range", "range"];

/**
 * The Front server: one Hono app, five kinds of handler, in this order.
 *
 * 1. `GET /assets/<version>/*`: htmx, Bulma and the bundle, immutable.
 * 2. `GET /uiroute/:name`: fetches the component's `{route, vm}` envelope from Quarkus and answers its HTML.
 * 3. `GET <Page URL>` (one per row of the Page table): fetches the page's routes in parallel and answers the fragment
 *    (an htmx request) or the full shell (anything else).
 * 4. `GET /`: a 302 to the default page, the first entry of the Page table.
 * 5. Everything else (Actions, SSE, /q/*): passed to Quarkus verbatim, method, body, status and headers. Problem details
 *    (`application/problem+json`, the answer of an Action to invalid input or a Business rule) get one change: their
 *    texts in the User's language, `text` next to each violation's code and next to the type (see problem-text.ts),
 *    without the upstream's `Content-Length`. The browser's form-problems extension shows them; it has no Message catalog.
 *
 * Rendered answers are in the User's language, the one of the `lang` cookie or of Accept-Language, and name in `Vary`
 * what they depend on. A page is `private` too: a cache shared by several users must not keep it.
 *
 * Quarkus decides what a user may see: a redirect, 401 or 403 from it is passed on unchanged, never rendered.
 */
export function createApp(options: FrontOptions): Hono<Env> {
	useCatalogs(options.catalogs, requestLanguage);
	const app = new Hono<Env>();
	const upstream = options.upstream.replace(/\/$/, "");
	const trusted = trustedProxies(options.trustedProxies ?? "");

	app.get("/assets/:version/*", async (c, next) => {
		if (c.req.param("version") !== options.version) return c.notFound();
		return serveStatic({
			root: options.assetsDir,
			rewriteRequestPath: (path) => path.slice(`/assets/${options.version}`.length),
			onFound: (_path, c) => {
				c.header("Cache-Control", options.immutable ? "public, max-age=31536000, immutable" : "no-cache");
			},
		})(c, next);
	}, (c) => c.notFound());

	app.use(contextStorage(), findLanguage([...options.catalogs.keys()]));

	app.get("/uiroute/:name", async (c) => {
		c.header("Vary", "Cookie, Accept-Language");
		const result = await fetchHtml(c, upstream, trusted, [{name: c.req.param("name")}]);
		if (result instanceof Response) return result;
		if ("status" in result) return c.html(errorHtml(result.message), result.status as any);
		return c.html(result.join(""));
	});

	for (const page of pageList) {
		app.get(page.path, async (c) => {
			c.header("Vary", "HX-Request, HX-Request-Type, Cookie, Accept-Language");
			c.header("Cache-Control", "private");
			const result = await fetchHtml(c, upstream, trusted, page.routes);
			if (result instanceof Response) return result;
			const failed = "status" in result;
			const fragment = failed ? errorHtml(result.message) : result.join("");
			const status = (failed ? result.status : 200) as any;
			if (isFragmentRequest(c)) return c.html(pageFragment(page, fragment), status);
			return c.html(shell({version: options.version, page, pages: pageList, fragment}), status);
		});
	}

	if (defaultPage) app.get("/", (c) => c.redirect(defaultPage.path, 302));

	const devReload = options.devReload;
	if (devReload) {
		// Dev only: the channel passes through, with DevReload events added (production passes it on unchanged).
		app.get("/ui-events", async (c) => {
			const response = await upstreamFetch(`${upstream}/ui-events`, {headers: forwardedHeaders(c, trusted), signal: c.req.raw.signal});
			if (!(response instanceof Response)) return c.html(errorHtml(response.message), response.status as any);
			if (!response.ok || !response.body) return passOn(c, response);
			return passOn(c, new Response(withDevReload(response.body, devReload), response));
		});
	}

	app.all("*", async (c) => {
		const response = await upstreamFetch(`${upstream}${pathAndQuery(c)}`, {
			method: c.req.method,
			headers: forwardedHeaders(c, trusted),
			body: ["GET", "HEAD"].includes(c.req.method) ? undefined : c.req.raw.body,
		});
		if (!(response instanceof Response)) return c.html(errorHtml(response.message), response.status as any);
		return passOn(c, await withProblemText(response));
	});

	return app;
}

/**
 * The upstream's event stream plus `event: DevReload` with the build id: first, and again on each rebuild. A message is
 * never cut in two: one that is due while an upstream message is half through waits for its end (a blank line).
 */
function withDevReload(upstream: ReadableStream<Uint8Array>, devReload: DevReload): ReadableStream<Uint8Array> {
	const encoder = new TextEncoder();
	const reader = upstream.getReader();
	let controller!: ReadableStreamDefaultController<Uint8Array>;
	let atMessageEnd = true;
	let due = false;
	let off = () => {};
	const send = () => {
		if (!atMessageEnd) {
			due = true;
			return;
		}
		due = false;
		try {
			controller.enqueue(encoder.encode(`event: DevReload\ndata: ${JSON.stringify({id: devReload.id()})}\n\n`));
		} catch {
			off(); // the stream is closed
		}
	};
	return new ReadableStream<Uint8Array>({
		start(c) {
			controller = c;
			off = devReload.onChange(send);
			send();
		},
		async pull(c) {
			const {done, value} = await reader.read();
			if (done) {
				off();
				c.close();
				return;
			}
			c.enqueue(value);
			atMessageEnd = value.length >= 2 && value[value.length - 1] === 10 && value[value.length - 2] === 10;
			if (atMessageEnd && due) send();
		},
		async cancel(reason) {
			off();
			await reader.cancel(reason);
		},
	});
}

/** Starts the Front server on Node. */
export function serveFront(options: FrontOptions & {port: number; hostname?: string}): ServerType {
	const app = createApp(options);
	return serve({fetch: app.fetch, port: options.port, hostname: options.hostname});
}

/**
 * An htmx request that swaps part of the page gets the fragment. A full load, a reload, a new tab and htmx's history
 * restore (`HX-Request-Type: full`) get the shell.
 */
function isFragmentRequest(c: Context): boolean {
	return c.req.header("HX-Request") === "true" && c.req.header("HX-Request-Type") !== "full";
}

/** A failure the Front server answers with its own HTML, under this status. The message is in the User's language. */
type Failure = {status: number; message: string};

/**
 * Fetches the envelopes of `pageRoutes` in parallel and renders each. Returns the HTML in order; Quarkus's own
 * redirect, 401 or 403, to pass on unchanged; or a Failure for anything else (another status, an unreachable Quarkus,
 * a render error).
 */
async function fetchHtml(c: Context, upstream: string, trusted: BlockList, pageRoutes: readonly {name: string; query?: object}[]): Promise<string[] | Response | Failure> {
	const headers = forwardedHeaders(c, trusted);
	for (const name of CONDITIONAL_HEADERS) headers.delete(name);
	headers.set("Accept", "application/json");
	const responses = await Promise.all(pageRoutes.map((route) =>
		upstreamFetch(`${upstream}/uiroute/${encodeURIComponent(route.name)}${routeQuery(c, route.query)}`, {headers})));

	const failed = responses.find((r) => r instanceof Response && r.status !== 200) ?? responses.find((r) => !(r instanceof Response));
	if (failed && !(failed instanceof Response)) return failed;
	if (failed instanceof Response) {
		if (isRedirect(failed.status) || failed.status === 401 || failed.status === 403) return passOn(c, failed);
		return {status: failed.status, message: t("common.error.answered", {status: failed.status})};
	}
	try {
		const out: string[] = [];
		for (const response of responses as Response[]) {
			const envelope = await response.json() as {route: string; vm: unknown};
			out.push(render(routes, envelope.route, envelope.vm));
		}
		return out;
	} catch (e) {
		console.error("Rendering failed", e);
		return {status: 500, message: t("common.error.render")};
	}
}

/** fetch() to Quarkus, redirects not followed; an unreachable Quarkus is a 502. */
async function upstreamFetch(url: string, init: RequestInit): Promise<Response | Failure> {
	try {
		return await fetch(url, {...init, redirect: "manual", duplex: "half"} as RequestInit);
	} catch (e) {
		console.error(`Upstream ${url} unreachable`, e);
		return {status: 502, message: t("common.error.unreachable")};
	}
}

/**
 * The request's headers, minus those that describe the hop and any X-Forwarded-*, plus fresh X-Forwarded-Host, -Proto
 * and -For: Quarkus builds absolute URLs and logs from them (quarkus.http.proxy.*).
 *
 * - Host is always the Host header: some proxies pass on an X-Forwarded-Host the browser made up.
 * - Proto is the one a trusted proxy sent, else this request's own.
 * - For is one address only, since Quarkus takes the leftmost and a browser can put anything there: see clientAddress().
 */
function forwardedHeaders(c: Context, trusted: BlockList): Headers {
	const received = c.req.raw.headers;
	const headers = new Headers(received);
	for (const name of HOP_REQUEST_HEADERS) headers.delete(name);
	for (const name of [...headers.keys()]) if (name.startsWith("x-forwarded-")) headers.delete(name);
	const url = new URL(c.req.url);
	const peer = getConnInfo(c).remote.address;
	const viaProxy = peer !== undefined && isTrusted(trusted, peer);
	headers.set("X-Forwarded-Host", c.req.header("host") ?? url.host);
	headers.set("X-Forwarded-Proto", (viaProxy && received.get("x-forwarded-proto")) || url.protocol.replace(":", ""));
	const address = viaProxy ? clientAddress(received.get("x-forwarded-for"), trusted) ?? peer : peer;
	if (address) headers.set("X-Forwarded-For", address);
	return headers;
}

/**
 * Each proxy appends the address it was called from to X-Forwarded-For, so the rightmost entry that is not a trusted
 * proxy is the client. What stands left of it came from the client and may be forged.
 */
function clientAddress(forwardedFor: string | null, trusted: BlockList): string | undefined {
	const entries = (forwardedFor ?? "").split(",").map((entry) => entry.trim());
	return entries.findLast((entry) => entry !== "" && !isTrusted(trusted, entry));
}

/** An IPv4 range also matches the IPv4-mapped form, ::ffff:10.0.0.1, which Node reports when it listens on `::`. */
function isTrusted(trusted: BlockList, address: string): boolean {
	const family = isIP(address);
	return family !== 0 && trusted.check(address, family === 6 ? "ipv6" : "ipv4");
}

/** Parses FrontOptions.trustedProxies. Throws on anything else than an address or a range, so a typo stops the start. */
function trustedProxies(setting: string): BlockList {
	const trusted = new BlockList();
	for (const entry of setting.split(",").map((e) => e.trim()).filter((e) => e !== "")) {
		const [, address = "", prefix] = /^([^/]+)(?:\/(\d{1,3}))?$/.exec(entry) ?? [];
		const bits = isIP(address) === 6 ? 128 : 32;
		if (!isIP(address) || Number(prefix ?? bits) > bits) {
			throw new Error(`Trusted proxies: "${entry}" is not an address or a CIDR range such as 10.0.0.0/8`);
		}
		trusted.addSubnet(address, Number(prefix ?? bits), bits === 128 ? "ipv6" : "ipv4");
	}
	return trusted;
}

/** Problem details with their texts in the request's language; any other answer as it is, still streaming. */
async function withProblemText(response: Response): Promise<Response> {
	if (!(response.headers.get("content-type") ?? "").includes("application/problem+json")) return response;
	// passOn drops the upstream's Content-Length, which the longer body no longer matches.
	return new Response(withText(await response.text(), translate), response);
}

/** Quarkus's answer, unchanged but for the hop headers. Each Set-Cookie stays a header of its own. */
function passOn(c: Context, response: Response): Response {
	response.headers.forEach((value, name) => {
		if (!HOP_ANSWER_HEADERS.includes(name)) c.header(name, value, {append: true});
	});
	for (const cookie of response.headers.getSetCookie()) c.header("Set-Cookie", cookie, {append: true});
	return response.body
		? c.body(response.body, response.status as ContentfulStatusCode)
		: c.body(null, response.status as StatusCode);
}

/** The browser's query, overridden by the page's fixed query for the route (typed against the spec in pages.ts). */
function routeQuery(c: Context, fixed: object | undefined): string {
	const query = new URLSearchParams(new URL(c.req.url).search);
	for (const [name, value] of Object.entries(fixed ?? {})) query.set(name, String(value));
	const s = query.toString();
	return s ? `?${s}` : "";
}

function pathAndQuery(c: Context): string {
	const url = new URL(c.req.url);
	return url.pathname + url.search;
}

function isRedirect(status: number): boolean {
	return status >= 300 && status < 400 && status !== 304;
}
