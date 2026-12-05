import {expect, Page, test} from "@playwright/test";

// The reservation page of the htmx-hono reservation slice: envelopes rendered in the browser, the 400 form flow, the 204 + HX-Trigger
// re-fetch, and the 5xx banner. Delete this spec with feature.reservation.

// Component routes live under /uiroute/{name}; anchored, so ReservationList would not also match ReservationListItem.
const uiroute = (name: string) => new RegExp(`/uiroute/${name}(\\?|$)`);

// index.html is an empty shell: the page arrives with the load-triggered GET /uiroute/ReservationPage.
async function gotoReservations(page: Page) {
	await page.goto("/");
	await expect(page.getByRole("heading", {name: "Reservations"})).toBeVisible();
}

test("the page is rendered from the ReservationPage envelope", async ({page}) => {
	await gotoReservations(page);
	await page.waitForTimeout(500);
	await expect(page.getByRole("button", {name: "Add"})).toBeVisible();
	await expect(page.locator("#error-banner")).toBeHidden();
});

test("invalid input re-renders the form with its errors and values", async ({page}) => {
	await gotoReservations(page);
	await page.getByLabel("Persons").fill("many");
	await page.getByRole("button", {name: "Add"}).click();
	await expect(page.getByText("must not be blank")).toBeVisible();
	await expect(page.getByText("must be a number")).toBeVisible();
	await expect(page.getByLabel("Persons")).toHaveValue("many");
	await expect(page.locator("#error-banner")).toBeHidden();
});

test("adding re-fetches the list and an empty form", async ({page}) => {
	const name = `Ada ${Date.now()}`; // accepted reservations outlive a test: unique per run
	await gotoReservations(page);
	await page.getByLabel("Name").fill(name);
	await page.getByLabel("Persons").fill("3");
	await Promise.all([
		page.waitForResponse((r) => uiroute("ReservationList").test(r.url())),
		page.getByRole("button", {name: "Add"}).click(),
	]);
	await expect(page.getByRole("listitem").filter({hasText: `${name}: 3 persons`})).toBeVisible();
	await expect(page.getByLabel("Name")).toHaveValue("");
	await expect(page.getByLabel("Persons")).toHaveValue("");
});

test("a 5xx shows the banner and swaps nothing", async ({page}) => {
	await gotoReservations(page);
	await page.route(uiroute("ReservationList"), (route) =>
		route.fulfill({status: 500, contentType: "text/html", body: "<h1>Internal Server Error</h1>"}));
	await page.getByLabel("Name").fill("Bob");
	await page.getByLabel("Persons").fill("1");
	// Wait for the failed re-fetch itself: asserting that nothing was swapped is only meaningful after it.
	await Promise.all([
		page.waitForResponse((r) => uiroute("ReservationList").test(r.url()) && r.status() === 500),
		page.getByRole("button", {name: "Add"}).click(),
	]);
	await expect(page.locator("#error-banner")).toBeVisible();
	await expect(page.getByRole("heading", {name: "Internal Server Error"})).toHaveCount(0);
	await expect(page.getByRole("heading", {name: "Reservations"})).toBeVisible();
});
