import {expect, test} from "@playwright/test";
import {freeAllTables, openPage, openRestaurant, seatGuests} from "./restaurant";

// The push channel (GET /ui-events): every page opens it once, and on every opening, the first time included, its
// components that list ChannelOpened fetch again. A page whose channel was down therefore shows what it missed as soon
// as the channel is back. Delete this spec with the channel.

// The tables are shared by every test: each starts with all of them free, so without orders.
test.beforeEach(async ({page}) => {
	await freeAllTables(page);
});

test("a page catches up on what it missed while its channel was down", async ({context, page}) => {
	const item = `salad ${Date.now()}`; // unique per run
	const watcher = await context.newPage();
	try {
		await openRestaurant(watcher);
		await openPage(watcher, "Kitchen");
		await expect(watcher.locator("#kitchen-orders")).toContainText("No orders yet.");
		await watcher.evaluate(() => {
			(window as any).__opened = 0;
			document.body.addEventListener("ChannelOpened", () => (window as any).__opened++);
		});

		// The watcher's channel closes (its element leaves the page), and the order is placed meanwhile.
		await watcher.evaluate(() => document.querySelector("[hx-sse\\:connect]")!.remove());
		const {row} = await seatGuests(page, `Keller ${Date.now()}`, 2);
		await row.getByLabel("Meal or beverage").fill(item);
		await row.getByLabel("Quantity").fill("1");
		await row.getByRole("button", {name: "Send to kitchen"}).click();
		await expect(row).toContainText(`1× ${item}`);

		// The channel opens again: ChannelOpened makes the Kitchen list fetch again, without a reload.
		await watcher.evaluate(() => {
			const channel = document.createElement("div");
			channel.setAttribute("hx-sse:connect", "/ui-events");
			channel.setAttribute("hx-ui-events", "");
			document.body.prepend(channel);
			(window as any).htmx.process(channel);
		});
		await expect.poll(() => watcher.evaluate(() => (window as any).__opened), {timeout: 60_000}).toBeGreaterThan(0);
		await expect(watcher.locator("#kitchen-orders tr").filter({hasText: item})).toHaveCount(1, {timeout: 60_000});
	} finally {
		await watcher.close();
	}
});
