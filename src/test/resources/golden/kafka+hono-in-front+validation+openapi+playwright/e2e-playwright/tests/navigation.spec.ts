import {expect, Page, Request, test} from "@playwright/test";

// Navigation between Page URLs behind the Front server: a link swaps #app and pushes its Page URL, a component swap
// pushes nothing; back, forward and reload show the page of the URL; a 401 loads the requested Page URL as a full page,
// a 403 shows the banner. Uses the two pages of the reservation slice: adapt it when they change.

const reservations = "/reservations"; // a key of the Page table (app/pages.ts)
const newReservation = "/reservations/new"; // a key of the Page table (app/pages.ts)

const isPage = (path: string) => (url: URL) => url.pathname === path;
const isFragmentRequest = (request: Request) => request.headers()["hx-request"] === "true";

/** Marks the document: the mark is gone after a full page load, and stays across htmx swaps. */
async function markDocument(page: Page) {
	await page.evaluate(() => ((window as any).__sameDocument = true));
}

async function sameDocument(page: Page): Promise<boolean> {
	return page.evaluate(() => (window as any).__sameDocument === true);
}

async function gotoReservations(page: Page) {
	await page.goto(reservations);
	await expect(page.getByRole("heading", {name: "Reservations"})).toBeVisible();
	await markDocument(page);
}

async function followLinkToNewReservation(page: Page) {
	await Promise.all([
		page.waitForResponse((r) => isPage(newReservation)(new URL(r.url())) && isFragmentRequest(r.request())),
		page.getByRole("link", {name: "New reservation"}).click(),
	]);
	await expect(page).toHaveURL(newReservation);
}

async function expectNewReservationPage(page: Page) {
	await expect(page.getByLabel("Name")).toBeVisible();
	await expect(page.getByRole("heading", {name: "Reservations"})).toHaveCount(0);
	await expect(page).toHaveTitle(/^New reservation\b/);
}

async function expectReservationsPage(page: Page) {
	await expect(page.getByRole("heading", {name: "Reservations"})).toBeVisible();
	await expect(page).toHaveTitle(/^Reservations\b/);
}

test("a link swaps the page in place and pushes its Page URL", async ({page}) => {
	await gotoReservations(page);
	await followLinkToNewReservation(page);
	await expectNewReservationPage(page);
	expect(await sameDocument(page)).toBe(true);
});

test("back, forward and reload show the page of the URL", async ({page}) => {
	await gotoReservations(page);
	await followLinkToNewReservation(page);
	await page.goBack();
	await expect(page).toHaveURL(reservations);
	await expectReservationsPage(page);
	await page.goForward();
	await expect(page).toHaveURL(newReservation);
	await expectNewReservationPage(page);
	await page.reload();
	await expect(page).toHaveURL(newReservation);
	await expectNewReservationPage(page);
});

test("a component swap pushes nothing", async ({page}) => {
	await gotoReservations(page);
	const before = await page.evaluate(() => history.length);
	await page.getByLabel("Name").fill(`Grace ${Date.now()}`);
	await page.getByLabel("Persons").fill("2");
	await Promise.all([
		page.waitForResponse((r) => /\/uiroute\/ReservationList(\?|$)/.test(r.url())),
		page.getByRole("button", {name: "Add"}).click(),
	]);
	await expect(page).toHaveURL(reservations);
	expect(await page.evaluate(() => history.length)).toBe(before);
});

test("a 401 loads the requested Page URL as a full page", async ({page}) => {
	await gotoReservations(page);
	// Only htmx's request is refused: the full page load that follows goes through.
	await page.route(isPage(newReservation), (route) =>
		isFragmentRequest(route.request()) ? route.fulfill({status: 401, body: ""}) : route.fallback());
	await Promise.all([
		page.waitForResponse((r) => isPage(newReservation)(new URL(r.url())) && !isFragmentRequest(r.request())),
		page.getByRole("link", {name: "New reservation"}).click(),
	]);
	await expect(page).toHaveURL(newReservation);
	await expectNewReservationPage(page);
	expect(await sameDocument(page)).toBe(false);
});

test("a 403 shows the banner and keeps the page and its URL", async ({page}) => {
	await gotoReservations(page);
	await page.route(isPage(newReservation), (route) => route.fulfill({status: 403, contentType: "text/html", body: "<h1>Forbidden</h1>"}));
	await Promise.all([
		page.waitForResponse((r) => isPage(newReservation)(new URL(r.url())) && r.status() === 403),
		page.getByRole("link", {name: "New reservation"}).click(),
	]);
	await expect(page.locator("#error-banner")).toHaveText("You are not allowed to do this.");
	await expect(page).toHaveURL(reservations);
	await expectReservationsPage(page);
	await expect(page.getByRole("heading", {name: "Forbidden"})).toHaveCount(0);
	expect(await sameDocument(page)).toBe(true);
});
