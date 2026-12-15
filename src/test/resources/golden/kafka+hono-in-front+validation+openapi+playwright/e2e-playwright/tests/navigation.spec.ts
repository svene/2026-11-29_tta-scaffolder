import {expect, Page, Request, test} from "@playwright/test";
import {heading, PageName, requestTable, restaurantURL} from "./restaurant";

// Navigation between Page URLs behind the Front server: / redirects to the default page; a menu link swaps #app and
// pushes its Page URL, a component swap pushes nothing; a deep link, a reload, back and forward show the page of the
// URL; a 401 loads the requested Page URL as a full page, a 403 shows the banner. Uses the pages of the Page table: adapt
// it when they change.

const restaurant = restaurantURL; // a key of the Page table (app/pages.ts), the default page
const tables = "/tables"; // a key of the Page table
const kitchen = "/kitchen"; // a key of the Page table

const isPage = (path: string) => (url: URL) => url.pathname === path;
const isFragmentRequest = (request: Request) => request.headers()["hx-request"] === "true";

/** Marks the document: the mark is gone after a full page load, and stays across htmx swaps. */
async function markDocument(page: Page) {
	await page.evaluate(() => ((window as any).__sameDocument = true));
}

async function sameDocument(page: Page): Promise<boolean> {
	return page.evaluate(() => (window as any).__sameDocument === true);
}

async function gotoRestaurant(page: Page) {
	await page.goto(restaurant);
	await expectPage(page, "Restaurant");
	await markDocument(page);
}

async function followMenuLink(page: Page, name: PageName, path: string) {
	await Promise.all([
		page.waitForResponse((r) => isPage(path)(new URL(r.url())) && isFragmentRequest(r.request())),
		page.getByRole("link", {name, exact: true}).click(),
	]);
	await expect(page).toHaveURL(path);
}

/** The page is shown: its heading and title, and no other page's heading. */
async function expectPage(page: Page, name: PageName) {
	await expect(heading(page, name)).toBeVisible();
	await expect(page).toHaveTitle(new RegExp(`^${name}\\b`));
	for (const other of (["Restaurant", "Tables", "Kitchen"] as PageName[]).filter((p) => p !== name)) {
		await expect(heading(page, other)).toHaveCount(0);
	}
}

test("/ redirects to the default page", async ({page}) => {
	await page.goto("/");
	await expect(page).toHaveURL(restaurant);
	await expectPage(page, "Restaurant");
});

test("a deep link shows its page", async ({page}) => {
	await page.goto(kitchen);
	await expect(page).toHaveURL(kitchen);
	await expectPage(page, "Kitchen");
	await page.goto(tables);
	await expect(page).toHaveURL(tables);
	await expectPage(page, "Tables");
});

test("reload shows the page of the URL", async ({page}) => {
	await gotoRestaurant(page);
	await page.reload();
	await expect(page).toHaveURL(restaurant);
	await expectPage(page, "Restaurant");
	expect(await sameDocument(page)).toBe(false);
});

test("the menu links swap each page in place and push its Page URL", async ({page}) => {
	await gotoRestaurant(page);
	await followMenuLink(page, "Tables", tables);
	await expectPage(page, "Tables");
	await followMenuLink(page, "Kitchen", kitchen);
	await expectPage(page, "Kitchen");
	await followMenuLink(page, "Restaurant", restaurant);
	await expectPage(page, "Restaurant");
	expect(await sameDocument(page)).toBe(true);
});

test("back, forward and reload show the page of the URL", async ({page}) => {
	await gotoRestaurant(page);
	await followMenuLink(page, "Tables", tables);
	await followMenuLink(page, "Kitchen", kitchen);
	await page.goBack();
	await expect(page).toHaveURL(tables);
	await expectPage(page, "Tables");
	await page.goBack();
	await expect(page).toHaveURL(restaurant);
	await expectPage(page, "Restaurant");
	await page.goForward();
	await expect(page).toHaveURL(tables);
	await expectPage(page, "Tables");
	await page.goForward();
	await expect(page).toHaveURL(kitchen);
	await page.reload();
	await expect(page).toHaveURL(kitchen);
	await expectPage(page, "Kitchen");
});

test("a component swap pushes nothing", async ({page}) => {
	await gotoRestaurant(page);
	const before = await page.evaluate(() => history.length);
	// Seven persons fit no table, so the request seats nobody.
	await Promise.all([
		page.waitForResponse((r) => /\/uiroute\/PendingBookings(\?|$)/.test(r.url())),
		requestTable(page, `Grace ${Date.now()}`, 7),
	]);
	await expect(page).toHaveURL(restaurant);
	expect(await page.evaluate(() => history.length)).toBe(before);
});

test("a 401 loads the requested Page URL as a full page", async ({page}) => {
	await gotoRestaurant(page);
	// Only htmx's request is refused: the full page load that follows goes through. The menu link of the page itself
	// is enough: a 401 does not depend on a second page.
	await page.route(isPage(restaurant), (route) =>
		isFragmentRequest(route.request()) ? route.fulfill({status: 401, body: ""}) : route.fallback());
	await Promise.all([
		page.waitForResponse((r) => isPage(restaurant)(new URL(r.url())) && !isFragmentRequest(r.request())),
		page.getByRole("link", {name: "Restaurant", exact: true}).click(),
	]);
	await expect(page).toHaveURL(restaurant);
	await expectPage(page, "Restaurant");
	expect(await sameDocument(page)).toBe(false);
});

test("a 403 shows the banner and keeps the page and its URL", async ({page}) => {
	await gotoRestaurant(page);
	await page.route(isPage(restaurant), (route) => route.fulfill({status: 403, contentType: "text/html", body: "<h1>Forbidden</h1>"}));
	await Promise.all([
		page.waitForResponse((r) => isPage(restaurant)(new URL(r.url())) && r.status() === 403),
		page.getByRole("link", {name: "Restaurant", exact: true}).click(),
	]);
	await expect(page.locator("#error-banner")).toHaveText("You are not allowed to do this.");
	await expect(page).toHaveURL(restaurant);
	await expectPage(page, "Restaurant");
	await expect(page.getByRole("heading", {name: "Forbidden"})).toHaveCount(0);
	expect(await sameDocument(page)).toBe(true);
});
