import {expect, Page, test} from "@playwright/test";

// The order section of the htmx-hono order slice: an order submitted in the form goes through Kafka and back, and the
// server pushes OrderReceived over server-sent events, so the kitchen's list updates without a reload. Delete this spec
// with feature.order.

// index.html loads the order section with a load-triggered GET /uiroute/OrderPage.
async function gotoOrders(page: Page) {
	await page.goto("/");
	await expect(page.getByRole("heading", {name: "Orders"})).toBeVisible();
}

test("invalid input re-renders the order form with its errors and values", async ({page}) => {
	await gotoOrders(page);
	await page.getByLabel("Quantity").fill("lots");
	await page.getByRole("button", {name: "Send to kitchen"}).click();
	await expect(page.getByText("must be a number")).toBeVisible();
	await expect(page.getByLabel("Quantity")).toHaveValue("lots");
	await expect(page.locator("#error-banner")).toBeHidden();
});

test("a submitted order shows up in the kitchen's list via Kafka and server-sent events", async ({page}) => {
	const item = `soup ${Date.now()}`; // received orders outlive a test: unique per run
	await gotoOrders(page);
	await page.getByLabel("Item").fill(item);
	await page.getByLabel("Quantity").fill("2");
	await page.getByRole("button", {name: "Send to kitchen"}).click();
	await expect(page.getByLabel("Item")).toHaveValue("");
	// No reload: the list re-fetches itself when the server pushes OrderReceived.
	await expect(page.getByRole("listitem").filter({hasText: `${item}: 2`})).toBeVisible({timeout: 30_000});
});
