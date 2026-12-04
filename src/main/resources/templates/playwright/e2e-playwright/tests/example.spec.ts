import {expect, Page, test} from "@playwright/test";

// The example page of the htmx-hono example: envelopes rendered in the browser, the 400 form flow, the 204 + HX-Trigger
// re-fetch, and the 5xx banner. Delete this spec with feature.example.

// Component routes live under /uiroute/{name}; anchored, so ExampleList would not also match ExampleListItem.
const uiroute = (name: string) => new RegExp(`/uiroute/${name}(\\?|$)`);

// index.html is an empty shell: the page arrives with the load-triggered GET /uiroute/ExamplePage.
async function gotoExamples(page: Page) {
	await page.goto("/");
	await expect(page.getByRole("heading", {name: "Examples"})).toBeVisible();
}

test("the page is rendered from the ExamplePage envelope", async ({page}) => {
	await gotoExamples(page);
	await expect(page.getByRole("button", {name: "Add"})).toBeVisible();
	await expect(page.locator("#error-banner")).toBeHidden();
});

test("invalid input re-renders the form with its errors and values", async ({page}) => {
	await gotoExamples(page);
	await page.getByLabel("Count").fill("many");
	await page.getByRole("button", {name: "Add"}).click();
	await expect(page.getByText("must not be blank")).toBeVisible();
	await expect(page.getByText("must be a number")).toBeVisible();
	await expect(page.getByLabel("Count")).toHaveValue("many");
	await expect(page.locator("#error-banner")).toBeHidden();
});

test("adding re-fetches the list and an empty form", async ({page}) => {
	const name = `Ada ${Date.now()}`; // accepted examples outlive a test: unique per run
	await gotoExamples(page);
	await page.getByLabel("Name").fill(name);
	await page.getByLabel("Count").fill("3");
	await Promise.all([
		page.waitForResponse((r) => uiroute("ExampleList").test(r.url())),
		page.getByRole("button", {name: "Add"}).click(),
	]);
	await expect(page.getByRole("listitem").filter({hasText: `3 x ${name}`})).toBeVisible();
	await expect(page.getByLabel("Name")).toHaveValue("");
	await expect(page.getByLabel("Count")).toHaveValue("");
});

test("a 5xx shows the banner and swaps nothing", async ({page}) => {
	await gotoExamples(page);
	await page.route(uiroute("ExampleList"), (route) =>
		route.fulfill({status: 500, contentType: "text/html", body: "<h1>Internal Server Error</h1>"}));
	await page.getByLabel("Name").fill("Bob");
	await page.getByLabel("Count").fill("1");
	// Wait for the failed re-fetch itself: asserting that nothing was swapped is only meaningful after it.
	await Promise.all([
		page.waitForResponse((r) => uiroute("ExampleList").test(r.url()) && r.status() === 500),
		page.getByRole("button", {name: "Add"}).click(),
	]);
	await expect(page.locator("#error-banner")).toBeVisible();
	await expect(page.getByRole("heading", {name: "Internal Server Error"})).toHaveCount(0);
	await expect(page.getByRole("heading", {name: "Examples"})).toBeVisible();
});
