import assert from "node:assert/strict";
import {describe, test} from "node:test";
import {routes} from "../src/inbound";
import {createApp} from "../src/server";
import {pageList, pages} from "../src/pages";
import {catalogs} from "./catalogs";

/*
 * The Render server alone, without Quarkus: what it makes of an envelope, not what a template draws. What Quarkus does
 * with its answers is in app-server's HtmlRenderTest.
 */
const app = createApp({version: "1.2.3", catalogs});
const name = Object.keys(pages)[0]!;
const page = pageList[0]!;
const post = (path: string, body: unknown, headers: Record<string, string> = {}) =>
	app.request(path, {method: "POST", body: JSON.stringify(body), headers: {"Content-Type": "application/json", ...headers}});
const renderPage = async (fragment: boolean, headers: Record<string, string> = {}) => {
	const response = await post("/render", {fragment, envelope: {page: name, parts: []}}, headers);
	assert.equal(response.status, 200);
	return response.text();
};

describe("a page's envelope", () => {
	test("gives the shell, with the assets and the Menu as plain, boosted links", async () => {
		const body = await renderPage(false);
		assert.match(body, /^<!doctype html>/);
		assert.match(body, /<main id="app">/);
		assert.match(body, /\/assets\/1\.2\.3\/js\/front\.js/);
		assert.match(body, /<nav [^>]*hx-boost:inherited="true"/);
		const nav = body.slice(body.indexOf("<nav"), body.indexOf("</nav>"));
		for (const p of pageList) assert.match(nav, new RegExp(`<a class="navbar-item" href="${p.path}">`));
		assert.doesNotMatch(nav, /hx-get|hx-push-url|hx-target/);
	});

	test("keeps the push channel across a body swap: id and hx-preserve", async () => {
		assert.match(await renderPage(false), /<div id="[^"]+" hx-sse:connect="\/ui-events" hx-ui-events hx-preserve/);
	});

	test("gives a fragment with the title first, without the shell", async () => {
		const body = await renderPage(true);
		assert.match(body, /^<title>[^<]+<\/title>/);
		assert.doesNotMatch(body, /<!doctype html>/);
	});
});

describe("the User's language", () => {
	const lang = async (headers: Record<string, string>) => /<html lang="([^"]*)">/.exec(await renderPage(false, headers))?.[1];

	test("is the cookie's, else the first of Accept-Language with a Message catalog, else English", async () => {
		assert.equal(await lang({"Accept-Language": "fr, en;q=0.5, de-CH;q=0.8"}), "de");
		assert.equal(await lang({"Accept-Language": "de", Cookie: "lang=en"}), "en");
		assert.equal(await lang({"Accept-Language": "de", Cookie: "lang=fr"}), "de");
		assert.equal(await lang({}), "en");
	});

	test("is the language of the title, the Menu, the app's name and the switcher", async () => {
		const body = await renderPage(false, {"Accept-Language": "de"});
		assert.ok(body.includes(`<title>de ${page.title} - de app.name</title>`), body);
		for (const p of pageList) assert.ok(body.includes(`href="${p.path}">de ${p.title}</a>`), p.path);
		assert.match(body, /<div id="app-name"[^>]*>de app\.name<\/div>/);
		assert.match(body, /<option value="de" selected>Deutsch<\/option>/);
		assert.ok((await renderPage(true, {"Accept-Language": "de"})).startsWith(`<title>de ${page.title} - de app.name</title>`));
	});

	test("the shell carries the texts the browser bundle shows, escaped", async () => {
		const banner = /<div id="error-banner"[^>]*>/.exec(await renderPage(false, {"Accept-Language": "de"}))?.[0] ?? "";
		for (const text of ["forbidden", "server", "request", "unexpected"]) {
			assert.ok(banner.includes(`data-${text}="de common.error.${text} &quot;&amp;"`), `${text}: ${banner}`);
		}
	});

	test("requests answered at the same time each get their own", async () => {
		const tags = Array.from({length: 20}, (_, i) => (i % 2 ? "de" : "en"));
		assert.deepEqual(await Promise.all(tags.map((tag) => lang({"Accept-Language": tag}))), tags);
	});
});

test("problem details get `text` next to each code; nothing else changes", async () => {
	const known = {detail: "known", pointer: "#/name", code: "app.name", params: {}};
	const unknown = {detail: "the server's English", pointer: "#/persons", code: "no.such.code", params: {}};
	const withoutCode = {detail: "no code", pointer: "#"};
	const problem = {type: "https://example.org/problems/table-not-occupied", title: "T", status: 409, errors: [known, unknown, withoutCode]};
	const response = await post("/problem-text", problem, {"Accept-Language": "de"});
	assert.equal(response.headers.get("content-type"), "application/problem+json");
	assert.deepEqual(await response.json(), {
		...problem,
		text: `de ${problem.type}`,
		errors: [{...known, text: "de app.name"}, {...unknown, text: "the server's English"}, withoutCode],
	});
});

test("an unknown route, an unknown page, a failing template or a broken body is a 500 without details", async () => {
	const route = Object.keys(routes)[0]!;
	const failures = [
		await post("/render", {fragment: true, envelope: {route: "nope", vm: {}}}),
		await post("/render", {fragment: true, envelope: {page: "nope", parts: []}}),
		await post("/render", {fragment: true, envelope: {route, vm: null}}),
		await app.request("/render", {method: "POST", body: "{"}),
	];
	for (const response of failures) {
		assert.equal(response.status, 500);
		assert.equal(await response.text(), "Rendering failed");
	}
});

test("/health answers the version", async () => {
	assert.deepEqual(await (await app.request("/health")).json(), {version: "1.2.3"});
});
