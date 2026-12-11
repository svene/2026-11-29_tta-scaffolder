import {expect, Page, test} from "@playwright/test";

// The order page of the order slice behind the Front server: an order submitted in the form goes through Kafka and
// back, and the server pushes OrderReceived over server-sent events (passed through by the Front server), so the
// kitchen's list updates without a reload. Delete this spec with feature.order.

// The Page URL "/orders" of the Page table (app/pages.ts), rendered by the Front server from the OrderPage envelope.
async function gotoOrders(page: Page) {
	await page.goto("/orders");
	await expect(page.getByRole("heading", {name: "Orders"})).toBeVisible();
}

test("a field the server rejects shows its problem detail on the order form", async ({page}) => {
	await gotoOrders(page);
	await page.getByLabel("Item").fill("   "); // passes `required`; only the server knows it is blank
	await page.getByLabel("Quantity").fill("2");
	await page.getByRole("button", {name: "Send to kitchen"}).click();
	const item = page.getByLabel("Item");
	await expect.poll(() => item.evaluate((e: HTMLInputElement) => e.validationMessage)).toBe("must not be blank");
	await expect(item).toHaveValue("   ");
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
