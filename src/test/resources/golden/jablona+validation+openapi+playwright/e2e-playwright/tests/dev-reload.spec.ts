import {type ChildProcess, spawn} from "node:child_process";
import {readFileSync, writeFileSync} from "node:fs";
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


/** The mark of mark() is gone: the page was reloaded. A page that is navigating right now has no context to ask: it is reloading. */
const reloaded = async (page: Page) =>
	page.evaluate(() => !((window as any).__marked ?? false)).catch((e: Error) => /context was destroyed|navigation/.test(e.message));

/** Changes a file while the page is open, expects the page to reload and show it, and takes the change back. */
async function reloadsOnChange(page: Page, file: string, change: (text: string) => string, shown: () => Promise<void>) {
	const original = readFileSync(file, "utf8");
	const changed = change(original);
	expect(changed, `the change to ${file}`).not.toBe(original);
	await record(page);
	await openRestaurant(page);
	await mark(page);
	// The channel opened, so the page has heard the build id it is on.
	await expect.poll(() => page.evaluate(() => (window as any).__devReloads.length), {timeout: 10_000}).toBeGreaterThan(0);

	try {
		writeFileSync(file, changed);
		await expect.poll(() => reloaded(page), {timeout: 30_000}).toBe(true);
		await shown();
		await mark(page);
	} finally {
		writeFileSync(file, original);
	}
	await expect.poll(() => reloaded(page), {timeout: 30_000}).toBe(true);
}

test("the page reloads when a template changes", async ({page}) => {
	test.skip(mode !== "dev", "only the dev profile sends DevReload");
	test.setTimeout(90_000);
	const shell = path.join(root, "inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/infra/Shell.jablona");
	await reloadsOnChange(page, shell, (text) => text.replace('<main id="app">', '<main id="app" data-dev-reload="changed">'),
		() => expect(page.locator("main#app")).toHaveAttribute("data-dev-reload", "changed"));
});

/** Starts what npm run dev runs in ui-browser, and waits for its first build. */
async function watchBundle(): Promise<ChildProcess> {
	const watcher = spawn(process.execPath, ["scripts/build.ts", "--watch"], {cwd: path.join(root, "ui-browser")});
	let output = "";
	for (const stream of [watcher.stdout, watcher.stderr]) stream.on("data", (data) => (output += data));
	try {
		await expect.poll(() => output, {timeout: 20_000}).toContain("ui-browser built");
	} catch (e) {
		watcher.kill();
		throw e;
	}
	return watcher;
}

test("the page reloads when the browser bundle is rebuilt", async ({page}) => {
	test.skip(mode !== "dev", "only the dev profile sends DevReload");
	test.setTimeout(90_000);
	const watcher = await watchBundle();
	try {
		await reloadsOnChange(page, path.join(root, "ui-browser/browser/main.ts"),
			(text) => `${text}\n(window as any).__rebuilt = true;\n`,
			() => expect.poll(() => page.evaluate(() => (window as any).__rebuilt)).toBe(true));
	} finally {
		watcher.kill();
	}
});
