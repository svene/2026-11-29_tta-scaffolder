import {expect, Page, Request, test} from "@playwright/test";

// Navigation between Page URLs behind the Front server: / redirects to the default page; a menu link swaps #app and
// pushes its Page URL, a component swap pushes nothing; back, forward and reload show the page of the URL; a 401 loads
// the requested Page URL as a full page, a 403 shows the banner. Uses the pages of the Page table: adapt it when they
// change.

const restaurant = "/restaurant"; // a key of the Page table (app/pages.ts), the default page
const frontendDemo = "/frontend-demo"; // not in the Page table yet: the Frontend demo page (part 2)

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
	await expectRestaurantPage(page);
	await markDocument(page);
}

async function followMenuLink(page: Page, name: string, path: string) {
	await Promise.all([
		page.waitForResponse((r) => isPage(path)(new URL(r.url())) && isFragmentRequest(r.request())),
		page.getByRole("link", {name}).click(),
	]);
	await expect(page).toHaveURL(path);
}

async function expectRestaurantPage(page: Page) {
	await expect(page.getByRole("heading", {name: "Restaurant"})).toBeVisible();
	await expect(page).toHaveTitle(/^Restaurant\b/);
}

async function expectFrontendDemoPage(page: Page) {
	await expect(page.getByRole("heading", {name: "Restaurant"})).toHaveCount(0);
	await expect(page).toHaveTitle(/^Frontend demo\b/);
}

test("/ redirects to the default page", async ({page}) => {
	await page.goto("/");
	await expect(page).toHaveURL(restaurant);
	await expectRestaurantPage(page);
});

test("reload shows the page of the URL", async ({page}) => {
	await gotoRestaurant(page);
	await page.reload();
	await expect(page).toHaveURL(restaurant);
	await expectRestaurantPage(page);
	expect(await sameDocument(page)).toBe(false);
});

// re-enable with the Frontend demo page (part 2)
test.fixme("a menu link swaps the page in place and pushes its Page URL", async ({page}) => {
	await gotoRestaurant(page);
	await followMenuLink(page, "Frontend demo", frontendDemo);
	await expectFrontendDemoPage(page);
	expect(await sameDocument(page)).toBe(true);
});

// re-enable with the Frontend demo page (part 2)
test.fixme("back, forward and reload show the page of the URL", async ({page}) => {
	await gotoRestaurant(page);
	await followMenuLink(page, "Frontend demo", frontendDemo);
	await page.goBack();
	await expect(page).toHaveURL(restaurant);
	await expectRestaurantPage(page);
	await page.goForward();
	await expect(page).toHaveURL(frontendDemo);
	await expectFrontendDemoPage(page);
	await page.reload();
	await expect(page).toHaveURL(frontendDemo);
	await expectFrontendDemoPage(page);
});

test("a component swap pushes nothing", async ({page}) => {
	await gotoRestaurant(page);
	const before = await page.evaluate(() => history.length);
	await page.getByLabel("Name").fill(`Grace ${Date.now()}`);
	await page.getByLabel("Persons").fill("2");
	await Promise.all([
		page.waitForResponse((r) => /\/uiroute\/ReservationList(\?|$)/.test(r.url())),
		page.getByRole("button", {name: "Reserve table"}).click(),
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
		page.getByRole("link", {name: "Restaurant"}).click(),
	]);
	await expect(page).toHaveURL(restaurant);
	await expectRestaurantPage(page);
	expect(await sameDocument(page)).toBe(false);
});

test("a 403 shows the banner and keeps the page and its URL", async ({page}) => {
	await gotoRestaurant(page);
	await page.route(isPage(restaurant), (route) => route.fulfill({status: 403, contentType: "text/html", body: "<h1>Forbidden</h1>"}));
	await Promise.all([
		page.waitForResponse((r) => isPage(restaurant)(new URL(r.url())) && r.status() === 403),
		page.getByRole("link", {name: "Restaurant"}).click(),
	]);
	await expect(page.locator("#error-banner")).toHaveText("You are not allowed to do this.");
	await expect(page).toHaveURL(restaurant);
	await expectRestaurantPage(page);
	await expect(page.getByRole("heading", {name: "Forbidden"})).toHaveCount(0);
	expect(await sameDocument(page)).toBe(true);
});
