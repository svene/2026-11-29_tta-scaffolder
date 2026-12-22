import {after, before, describe, test} from "node:test";
import assert from "node:assert/strict";
import {createServer, type IncomingMessage, type Server, type ServerResponse} from "node:http";
import {mkdtempSync, mkdirSync, rmSync, writeFileSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
import type {AddressInfo} from "node:net";
import type {ServerType} from "@hono/node-server";
import {serveFront} from "../src/server";
import {defaultPage, pageList} from "../src/pages";
import {catalogs} from "./catalogs";

/*
 * The Front server against a stub upstream: real sockets on both sides, no Quarkus. The stub answers every envelope
 * with a route the templates do not know, so render() writes its "route not found" HTML: the tests check what the
 * Front server does, not what a template draws. A request header `x-stub-status` makes the stub answer that status.
 */

/** A Business rule's problem: its type is a code of en.json, its violations have one code that is and one that isn't. */
const problemWithCodes = {
	type: "https://example.org/problems/table-not-occupied",
	title: "Table not occupied",
	status: 409,
	table: 3,
	errors: [
		{detail: "known", pointer: "#/name", code: "app.name", params: {}},
		{detail: "the server's English", pointer: "#/persons", code: "no.such.code", params: {}},
		{detail: "no code", pointer: "#"},
	],
};

type Seen = {method: string; url: string; headers: IncomingMessage["headers"]; body: string};

const seen: Seen[] = [];
const streams = new Set<ServerResponse>(); // the stub's open /ui-events streams
let upstream: Server;
let front: ServerType;
let base: string;
let assetsDir: string;
const page = pageList[0]!;

function stub(req: IncomingMessage, res: ServerResponse): void {
	let body = "";
	req.on("data", (chunk) => (body += chunk));
	req.on("end", () => {
		seen.push({method: req.method!, url: req.url!, headers: req.headers, body});
		const status = Number(req.headers["x-stub-status"] ?? 0);
		const url = new URL(req.url!, "http://stub");
		if (status === 302 || status === 301) {
			res.writeHead(status, {Location: "/login?next=%2F"}).end();
		} else if (status) {
			res.writeHead(status, {"Content-Type": "text/plain", "X-Stub": "yes"}).end(`upstream ${status}`);
		} else if (url.pathname === "/broken-envelope" || req.headers["x-stub-broken"]) {
			res.writeHead(200, {"Content-Type": "application/json"}).end("{not json");
		} else if (url.pathname.startsWith("/uiroute/")) {
			const name = decodeURIComponent(url.pathname.slice("/uiroute/".length));
			res.writeHead(200, {"Content-Type": "application/json"})
				.end(JSON.stringify({route: `stub:${name}${url.search}`, vm: {}}));
		} else if (url.pathname === "/ui-events") {
			res.writeHead(200, {"Content-Type": "text/event-stream", "X-Accel-Buffering": "no"});
			res.write(": open\n\n");
			res.write(`event: OrderPlaced\ndata: {"id":"1"}\n\n`);
			res.on("close", () => streams.delete(res));
			streams.add(res);
		} else if (url.pathname === "/no-content") {
			res.writeHead(204, {"HX-Trigger": "changed"}).end();
		} else if (url.pathname === "/problem") {
			res.writeHead(400, {"Content-Type": "application/problem+json"}).end(`{"title":"Bad"}`);
		} else if (url.pathname === "/problem-with-codes") {
			res.writeHead(409, {"Content-Type": "application/problem+json", "X-Stub": "yes"}).end(JSON.stringify(problemWithCodes));
		} else {
			res.writeHead(201, [
				["Content-Type", "application/json"],
				["Location", "/things/1"],
				["Set-Cookie", "a=1; Path=/"],
				["Set-Cookie", "b=2; Path=/; HttpOnly"],
			]).end(JSON.stringify({echo: body}));
		}
	});
}

before(async () => {
	upstream = createServer(stub);
	await new Promise<void>((resolve) => upstream.listen(0, "127.0.0.1", resolve));
	assetsDir = mkdtempSync(join(tmpdir(), "ui-hono-test-"));
	mkdirSync(join(assetsDir, "js"));
	writeFileSync(join(assetsDir, "js/front.js"), "/* bundle */");
	front = serveFront({
		port: 0,
		hostname: "127.0.0.1",
		upstream: `http://127.0.0.1:${(upstream.address() as AddressInfo).port}`,
		version: "1.2.3",
		assetsDir,
		immutable: true,
		catalogs,
	});
	await new Promise<void>((resolve) => front.once("listening", resolve));
	base = `http://127.0.0.1:${(front.address() as AddressInfo).port}`;
});

after(async () => {
	for (const stream of streams) stream.end();
	await new Promise((resolve) => front.close(resolve));
	await new Promise((resolve) => upstream.close(resolve));
	rmSync(assetsDir, {recursive: true, force: true});
});

function last(): Seen {
	return seen[seen.length - 1]!;
}

describe("pass-through", () => {
	test("method, body, status and headers reach the other side unchanged", async () => {
		const res = await fetch(`${base}/things?x=1`, {
			method: "POST",
			headers: {"Content-Type": "application/x-www-form-urlencoded", "HX-Request": "true", Cookie: "s=1"},
			body: "name=Ann&persons=2",
			redirect: "manual",
		});
		assert.equal(res.status, 201);
		assert.equal(await res.text(), JSON.stringify({echo: "name=Ann&persons=2"}));
		assert.equal(res.headers.get("location"), "/things/1");
		assert.deepEqual(res.headers.getSetCookie(), ["a=1; Path=/", "b=2; Path=/; HttpOnly"]);
		assert.equal(last().method, "POST");
		assert.equal(last().url, "/things?x=1");
		assert.equal(last().headers["content-type"], "application/x-www-form-urlencoded");
		assert.equal(last().headers["hx-request"], "true");
		assert.equal(last().headers["cookie"], "s=1");
	});

	test("X-Forwarded-* from the browser are dropped and fresh ones set", async () => {
		await fetch(`${base}/things`, {
			headers: {"X-Forwarded-For": "6.6.6.6", "X-Forwarded-Host": "evil.example", "X-Forwarded-Proto": "https", Forwarded: "for=6.6.6.6"},
		});
		const headers = last().headers;
		assert.equal(headers["x-forwarded-for"], "127.0.0.1");
		assert.equal(headers["x-forwarded-host"], new URL(base).host);
		assert.equal(headers["x-forwarded-proto"], "http");
		assert.equal(headers["forwarded"], undefined);
	});

	describe("behind a proxy", () => {
		/** The X-Forwarded-* the other side gets for a request with `headers`, sent from 127.0.0.1. */
		async function forwarded(trustedProxies: string | undefined, headers: Record<string, string>, hostname = "127.0.0.1") {
			const behind = serveFront({
				port: 0,
				hostname,
				upstream: `http://127.0.0.1:${(upstream.address() as AddressInfo).port}`,
				trustedProxies,
				version: "1.2.3",
				assetsDir,
				immutable: true,
				catalogs,
			});
			try {
				await new Promise<void>((resolve) => behind.once("listening", resolve));
				const host = `127.0.0.1:${(behind.address() as AddressInfo).port}`;
				await (await fetch(`http://${host}/things`, {headers})).text();
				const got = last().headers;
				assert.equal(got["x-forwarded-host"], host);
				assert.equal(got["forwarded"], undefined);
				assert.equal(got["x-forwarded-port"], undefined);
				return {proto: got["x-forwarded-proto"], for: got["x-forwarded-for"]};
			} finally {
				await new Promise((resolve) => behind.close(resolve));
			}
		}
		const CLIENT = "203.0.113.7";
		const SENT = {
			"X-Forwarded-For": CLIENT,
			"X-Forwarded-Proto": "https",
			"X-Forwarded-Host": "evil.example",
			"X-Forwarded-Port": "443",
			Forwarded: "for=6.6.6.6;host=evil.example",
		};

		test("from a trusted proxy the scheme and the client are kept, X-Forwarded-Host is not", async () => {
			assert.deepEqual(await forwarded("127.0.0.1", SENT), {proto: "https", for: CLIENT});
			assert.deepEqual(await forwarded("10.0.0.0/8, 127.0.0.0/8", SENT), {proto: "https", for: CLIENT});
		});

		test("from any other address everything is dropped", async () => {
			for (const others of [undefined, "", "10.0.0.0/8,::1"]) {
				assert.deepEqual(await forwarded(others, SENT), {proto: "http", for: "127.0.0.1"});
			}
		});

		test("an address the client put in front of its own is dropped", async () => {
			assert.equal((await forwarded("127.0.0.1", {...SENT, "X-Forwarded-For": `6.6.6.6, ${CLIENT}`})).for, CLIENT);
		});

		test("a chain of trusted proxies gives the client", async () => {
			const chain = {...SENT, "X-Forwarded-For": `6.6.6.6, ${CLIENT}, 10.0.0.9, ::ffff:10.0.0.8`};
			assert.equal((await forwarded("127.0.0.1,10.0.0.0/8", chain)).for, CLIENT);
		});

		test("an IPv4-mapped socket address matches an IPv4 range", async () => {
			assert.deepEqual(await forwarded("127.0.0.0/8", SENT, "::"), {proto: "https", for: CLIENT});
		});

		test("without the headers, or with trusted proxies only: the request's own scheme and the socket's address", async () => {
			assert.deepEqual(await forwarded("127.0.0.1", {}), {proto: "http", for: "127.0.0.1"});
			assert.equal((await forwarded("127.0.0.1,10.0.0.0/8", {"X-Forwarded-For": "10.0.0.9"})).for, "127.0.0.1");
		});

		test("a setting that is not an address or a range stops the start", async () => {
			for (const wrong of ["ingress.local", "10.0.0.0/", "10.0.0.0/33", "10.0.0/8", "10.0.0.0/8/8", "::1/129"]) {
				await assert.rejects(forwarded(wrong, {}), /is not an address or a CIDR range/, wrong);
			}
		});
	});

	test("a 204 stays without a body and without a content type; HX-Trigger is kept", async () => {
		const res = await fetch(`${base}/no-content`, {method: "DELETE"});
		assert.equal(res.status, 204);
		assert.equal(res.headers.get("content-type"), null);
		assert.equal(res.headers.get("hx-trigger"), "changed");
	});

	test("problem details without codes pass unchanged", async () => {
		const res = await fetch(`${base}/problem`, {method: "POST", body: ""});
		assert.equal(res.status, 400);
		assert.equal(res.headers.get("content-type"), "application/problem+json");
		assert.equal(await res.text(), `{"title":"Bad"}`);
	});

	test("problem details get `text` in the request's language, next to each code; nothing else changes", async () => {
		const res = await fetch(`${base}/problem-with-codes`, {method: "POST", body: "", headers: {"Accept-Language": "de"}});
		assert.equal(res.status, 409);
		assert.equal(res.headers.get("content-type"), "application/problem+json");
		assert.equal(res.headers.get("x-stub"), "yes");
		const body = await res.text();
		// Not the upstream's Content-Length, which would cut the longer body short.
		assert.ok([null, String(Buffer.byteLength(body))].includes(res.headers.get("content-length")));
		const [known, unknown, withoutCode] = problemWithCodes.errors;
		assert.deepEqual(JSON.parse(body), {
			...problemWithCodes,
			text: `de ${problemWithCodes.type}`,
			errors: [
				{...known, text: "de app.name"},
				// An unknown code: the server's English.
				{...unknown, text: "the server's English"},
				withoutCode,
			],
		});
	});

	test("a redirect is passed on, not followed", async () => {
		const res = await fetch(`${base}/things`, {headers: {"x-stub-status": "302"}, redirect: "manual"});
		assert.equal(res.status, 302);
		assert.equal(res.headers.get("location"), "/login?next=%2F");
	});
});

describe("Page URL", () => {
	test("a full load gets the shell, with the page's routes rendered in it", async () => {
		const res = await fetch(`${base}${page.path}`);
		assert.equal(res.status, 200);
		assert.match(res.headers.get("vary") ?? "", /^HX-Request, HX-Request-Type, Cookie, Accept-Language$/);
		const body = await res.text();
		assert.match(body, /^<!doctype html>/);
		assert.match(body, /<main id="app">/);
		assert.match(body, /\/assets\/1\.2\.3\/js\/front\.js/);
		for (const route of page.routes) assert.ok(body.includes(`stub:${route.name}`), route.name);
		for (const p of pageList) assert.ok(body.includes(`href="${p.path}"`), p.path);
	});

	test("the Menu is plain links, boosted from the nav", async () => {
		const body = await (await fetch(`${base}${page.path}`)).text();
		assert.match(body, /<nav [^>]*hx-boost:inherited="true"/);
		const nav = body.slice(body.indexOf("<nav"), body.indexOf("</nav>"));
		for (const p of pageList) assert.match(nav, new RegExp(`<a class="navbar-item" href="${p.path}">`));
		assert.doesNotMatch(nav, /hx-get|hx-push-url|hx-target/);
	});

	test("a boosted click (HX-Boosted, HX-Request-Type: full, HX-Target: body) gets the shell", async () => {
		const res = await fetch(`${base}${page.path}`, {
			headers: {"HX-Request": "true", "HX-Boosted": "true", "HX-Request-Type": "full", "HX-Target": "body"},
		});
		assert.match(res.headers.get("vary") ?? "", /^HX-Request, HX-Request-Type, Cookie, Accept-Language$/);
		assert.match(await res.text(), /^<!doctype html>/);
	});

	test("a history restore (HX-Request-Type: full, no HX-Request) gets the shell", async () => {
		const res = await fetch(`${base}${page.path}`, {headers: {"HX-Request-Type": "full", "HX-History-Restore-Request": "true"}});
		assert.match(await res.text(), /^<!doctype html>/);
	});

	test("an htmx request gets the fragment, with the title first", async () => {
		const res = await fetch(`${base}${page.path}`, {headers: {"HX-Request": "true", "HX-Request-Type": "partial"}});
		const body = await res.text();
		assert.match(res.headers.get("vary") ?? "", /^HX-Request, HX-Request-Type, Cookie, Accept-Language$/);
		assert.match(body, /^<title>[^<]+<\/title>/);
		assert.doesNotMatch(body, /<!doctype html>/);
		for (const route of page.routes) assert.ok(body.includes(`stub:${route.name}`), route.name);
	});

	test("htmx's history restore (HX-Request-Type: full) gets the shell", async () => {
		const res = await fetch(`${base}${page.path}`, {headers: {"HX-Request": "true", "HX-Request-Type": "full"}});
		assert.match(await res.text(), /^<!doctype html>/);
	});

	test("the push channel survives a body swap: id and hx-preserve", async () => {
		const body = await (await fetch(`${base}${page.path}`)).text();
		assert.match(body, /<div id="[^"]+" hx-sse:connect="\/ui-events" hx-ui-events hx-preserve/);
	});

	test("the envelopes are fetched as JSON, fresh, with the page's query", async () => {
		seen.length = 0;
		await fetch(`${base}${page.path}?q=a%20b`, {headers: {"If-None-Match": "\"x\"", Accept: "text/html"}});
		assert.equal(seen.length, page.routes.length);
		for (const s of seen) {
			assert.match(s.url, /^\/uiroute\/[^?]+\?q=a(\+|%20)b/);
			assert.equal(s.headers["accept"], "application/json");
			assert.equal(s.headers["if-none-match"], undefined);
		}
	});

	for (const status of [401, 403]) {
		test(`a ${status} from Quarkus is passed on, not rendered`, async () => {
			for (const url of [`${base}${page.path}`, `${base}/uiroute/${page.routes[0]!.name}`]) {
				const res = await fetch(url, {headers: {"x-stub-status": String(status), "HX-Request": "true"}});
				assert.equal(res.status, status);
				assert.equal(res.headers.get("x-stub"), "yes");
				assert.equal(await res.text(), `upstream ${status}`);
			}
		});
	}

	test("another failure becomes the Front server's HTML, with Quarkus's status", async () => {
		const res = await fetch(`${base}${page.path}`, {headers: {"x-stub-status": "404"}});
		assert.equal(res.status, 404);
		const body = await res.text();
		assert.match(body, /^<!doctype html>/);
		assert.match(body, /en common\.error\.answered 404/);
		assert.doesNotMatch(body, /upstream 404/);
	});

	test("an envelope that cannot be rendered is a 500 with an error banner", async () => {
		const res = await fetch(`${base}${page.path}`, {headers: {"x-stub-broken": "1", "HX-Request": "true"}});
		assert.equal(res.status, 500);
		assert.match(await res.text(), /en common\.error\.render/);
	});
});

describe("a Page URL and the Actions under its path", () => {
	/*
	 * A page is a GET of exactly its path; an Action under it (POST /tables/3/leave next to GET /tables) differs in
	 * method or in depth, so Hono's page route must not capture it: it goes to Quarkus verbatim.
	 */
	for (const p of pageList) {
		test(`${p.path}: a POST, a deeper path and a trailing slash go to Quarkus, not to the page`, async () => {
			for (const [method, path] of [["POST", p.path], ["POST", `${p.path}/3/leave`], ["POST", `${p.path}/3/orders`], ["GET", `${p.path}/3/leave`]] as const) {
				seen.length = 0;
				const res = await fetch(`${base}${path}`, {method, body: method === "POST" ? "item=Pasta&quantity=2" : undefined});
				assert.equal(res.status, 201, `${method} ${path}`);
				assert.equal(seen.length, 1, `${method} ${path}`);
				assert.equal(last().method, method);
				assert.equal(last().url, path);
				assert.match(res.headers.get("content-type") ?? "", /application\/json/);
			}
		});
	}

	test("a GET of a page path is answered by the Front server, one envelope request per route", async () => {
		for (const p of pageList) {
			seen.length = 0;
			const res = await fetch(`${base}${p.path}`);
			assert.match(res.headers.get("content-type") ?? "", /text\/html/, p.path);
			assert.equal(seen.length, p.routes.length, p.path);
			for (const s of seen) assert.match(s.url, /^\/uiroute\//, p.path);
		}
	});
});

describe("/uiroute/:name", () => {
	test("answers the rendered HTML of the envelope, with the request's query", async () => {
		const res = await fetch(`${base}/uiroute/${page.routes[0]!.name}?id=7`, {headers: {"HX-Request": "true"}});
		assert.equal(res.status, 200);
		assert.match(res.headers.get("content-type") ?? "", /text\/html/);
		assert.ok((await res.text()).includes(`stub:${page.routes[0]!.name}?id=7`));
		assert.equal(last().headers["accept"], "application/json");
	});
});

describe("the User's language", () => {
	const get = (path: string, headers: Record<string, string>) => fetch(`${base}${path}`, {headers});
	const lang = async (headers: Record<string, string>) =>
		/<html lang="([^"]*)">/.exec(await (await get(page.path, headers)).text())?.[1];

	test("is the cookie's, else the first of Accept-Language with a Message catalog, else English", async () => {
		assert.equal(await lang({"Accept-Language": "fr, en;q=0.5, de-CH;q=0.8"}), "de");
		assert.equal(await lang({"Accept-Language": "de", Cookie: "s=1; lang=en"}), "en");
		assert.equal(await lang({"Accept-Language": "de", Cookie: "lang=fr"}), "de");
		assert.equal(await lang({"Accept-Language": "fr"}), "en");
		assert.equal(await lang({"Accept-Language": "*"}), "en");
	});

	test("is the language of the title, the menu, the app's name and the switcher", async () => {
		const body = await (await get(page.path, {"Accept-Language": "de"})).text();
		// A page's title is a Message code, translated per request.
		assert.ok(body.includes(`<title>de ${page.title} - de app.name</title>`), body);
		for (const p of pageList) assert.ok(body.includes(`href="${p.path}">de ${p.title}</a>`), p.path);
		assert.match(body, /<div id="app-name"[^>]*>de app\.name<\/div>/);
		assert.match(body, /<select aria-label="de app\.language"/);
		assert.match(body, /<option value="en" >English<\/option>/);
		assert.match(body, /<option value="de" selected>Deutsch<\/option>/);
		const fragment = await (await get(page.path, {"Accept-Language": "de", "HX-Request": "true"})).text();
		assert.ok(fragment.startsWith(`<title>de ${page.title} - de app.name</title>`), fragment);
	});

	test("the shell carries the texts the browser bundle shows, escaped", async () => {
		for (const tag of ["en", "de"]) {
			const body = await (await get(page.path, {"Accept-Language": tag})).text();
			const banner = /<div id="error-banner"[^>]*>/.exec(body)?.[0] ?? "";
			for (const name of ["forbidden", "server", "request", "unexpected"]) {
				assert.ok(banner.includes(`data-${name}="${tag} common.error.${name} &quot;&amp;"`), `${tag} ${name}: ${banner}`);
			}
		}
	});

	test("requests answered at the same time each get their own", async () => {
		const tags = Array.from({length: 20}, (_, i) => (i % 2 ? "de" : "en"));
		assert.deepEqual(await Promise.all(tags.map((tag) => lang({"Accept-Language": tag}))), tags);
	});

	test("is the language of the Front server's own errors", async () => {
		const path = `/uiroute/${page.routes[0]!.name}`;
		assert.match(await (await get(path, {"Accept-Language": "de", "x-stub-status": "404"})).text(), /de common\.error\.answered 404/);
		assert.match(await (await get(path, {"Accept-Language": "de", "x-stub-broken": "1"})).text(), /de common\.error\.render/);
	});

	test("the answers name what they depend on; a shared cache must not keep a page", async () => {
		const whole = await get(page.path, {});
		assert.equal(whole.headers.get("vary"), "HX-Request, HX-Request-Type, Cookie, Accept-Language");
		assert.equal(whole.headers.get("cache-control"), "private");
		const component = await get(`/uiroute/${page.routes[0]!.name}`, {});
		assert.equal(component.headers.get("vary"), "Cookie, Accept-Language");
	});
});

describe("assets", () => {
	test("are served under the current version only, cached for a year", async () => {
		const res = await fetch(`${base}/assets/1.2.3/js/front.js`);
		assert.equal(res.status, 200);
		assert.equal(res.headers.get("cache-control"), "public, max-age=31536000, immutable");
		assert.equal(await res.text(), "/* bundle */");
		assert.equal((await fetch(`${base}/assets/1.2.2/js/front.js`)).status, 404);
		assert.equal((await fetch(`${base}/assets/1.2.3/js/missing.js`)).status, 404);
	});
});

/** Reads the stream until `text` has arrived (or fails after 5 s). */
async function readUntil(reader: ReadableStreamDefaultReader<Uint8Array>, text: string): Promise<string> {
	const decoder = new TextDecoder();
	let received = "";
	const deadline = Date.now() + 5000;
	while (!received.includes(text) && Date.now() < deadline) {
		const {done, value} = await reader.read();
		if (done) break;
		received += decoder.decode(value);
	}
	return received;
}

describe("the push channel (/ui-events)", () => {
	test("production passes it on without a DevReload event", async () => {
		const res = await fetch(`${base}/ui-events`);
		assert.equal(res.headers.get("x-accel-buffering"), "no", "an nginx in front must not buffer the stream");
		const reader = res.body!.getReader();
		const received = await readUntil(reader, "event: OrderPlaced");
		await reader.cancel();
		assert.match(received, /event: OrderPlaced\ndata: \{"id":"1"\}/);
		assert.doesNotMatch(received, /DevReload/);
	});

	test("dev adds DevReload with the build id on connect and on each change, and keeps the upstream's events", async () => {
		let id = "1";
		const listeners = new Set<() => void>();
		const dev = serveFront({
			port: 0,
			hostname: "127.0.0.1",
			upstream: `http://127.0.0.1:${(upstream.address() as AddressInfo).port}`,
			version: "dev",
			assetsDir,
			immutable: false,
			catalogs,
			devReload: {id: () => id, onChange: (l) => (listeners.add(l), () => listeners.delete(l))},
		});
		await new Promise<void>((resolve) => dev.once("listening", resolve));
		try {
			const res = await fetch(`http://127.0.0.1:${(dev.address() as AddressInfo).port}/ui-events`);
			assert.equal(res.headers.get("content-type"), "text/event-stream");
			const reader = res.body!.getReader();
			const first = await readUntil(reader, "event: OrderPlaced");
			assert.match(first, /: open\n\n/);
			assert.match(first, /event: DevReload\ndata: \{"id":"1"\}\n\n/);
			assert.match(first, /event: OrderPlaced\ndata: \{"id":"1"\}\n\n/);

			id = "2";
			for (const listener of listeners) listener();
			assert.match(await readUntil(reader, `{"id":"2"}`), /event: DevReload\ndata: \{"id":"2"\}\n\n/);

			await reader.cancel();
			await new Promise((resolve) => setTimeout(resolve, 100));
			assert.equal(listeners.size, 0, "the listener is gone with the page");
		} finally {
			await new Promise((resolve) => dev.close(resolve));
		}
	});
});

test("/ redirects to the default page, the first entry of the Page table", async () => {
	const res = await fetch(`${base}/`, {redirect: "manual"});
	assert.equal(res.status, 302);
	assert.equal(defaultPage, pageList[0]);
	assert.equal(res.headers.get("location"), defaultPage!.path);
});
