import {existsSync, readFileSync, utimesSync, writeFileSync} from "node:fs";
import path from "node:path";
import {expect, type Page, test} from "@playwright/test";
import {mode} from "../server";
import {openRestaurant} from "./restaurant";

// Dev reload is the UI event DevReload on the push channel (GET /ui-events), with the build id in its data: the page
// reloads when the id changes. Only the dev profile sends it. Delete this spec with the dev reload.

const root = path.join(__dirname, "..", "..");

/** Records every DevReload event the page hears, from the start of each load (capturing: body is not there yet). */
async function record(page: Page) {
	await page.addInitScript(() => {
		(window as any).__devReloads = [];
		document.addEventListener("DevReload", (e) => (window as any).__devReloads.push((e as CustomEvent).detail), true);
	});
}

/** Marks the page, so a reload shows as the mark being gone. */
async function mark(page: Page) {
	await page.evaluate(() => ((window as any).__marked = true));
}

test("production sends no DevReload event", async ({page}) => {
	test.skip(mode !== "jar", "the dev profile sends DevReload");
	await openRestaurant(page);
	const events = await page.evaluate(async () => {
		const response = await fetch("/ui-events");
		const reader = response.body!.getReader();
		const decoder = new TextDecoder();
		let received = "";
		const deadline = Date.now() + 3_000;
		while (Date.now() < deadline) {
			const next = await Promise.race([reader.read(), new Promise<null>((resolve) => setTimeout(() => resolve(null), 500))]);
			if (next === null) continue;
			if (next.done) break;
			received += decoder.decode(next.value);
		}
		await reader.cancel();
		return received;
	});
	expect(events).toContain(": open");
	expect(events).not.toContain("DevReload");
});

// The browser bundle's entry: esbuild watches it (npm run dev), and a changed file is a rebuild.
const entry = path.join(root, "ui-hono/browser/main.ts");

/** Changes the entry, which rebuilds the browser bundle. Returns what undoes it: the page reloads once more. */
function rebuild(page: Page): () => Promise<void> {
	const original = readFileSync(entry, "utf8");
	writeFileSync(entry, `${original}\n// dev-reload.spec.ts\n`);
	return async () => {
		await mark(page);
		writeFileSync(entry, original);
		await expect.poll(() => reloaded(page), {timeout: 30_000}).toBe(true);
	};
}

/** The mark of mark() is gone: the page was reloaded. A page that is navigating right now has no context to ask: it is reloading. */
const reloaded = async (page: Page) =>
	page.evaluate(() => !((window as any).__marked ?? false)).catch((e: Error) => /context was destroyed|navigation/.test(e.message));

test("the page reloads when the browser bundle is rebuilt", async ({page}) => {
	test.skip(mode !== "dev", "only the dev profile sends DevReload");
	test.setTimeout(60_000);
	await record(page);
	await openRestaurant(page);
	await mark(page);
	// The channel opened, so the page has heard the build id it is on.
	await expect.poll(() => page.evaluate(() => (window as any).__devReloads.length), {timeout: 10_000}).toBeGreaterThan(0);

	const undo = rebuild(page);
	try {
		await expect.poll(() => reloaded(page), {timeout: 30_000}).toBe(true);
	} finally {
		await undo();
	}
});
