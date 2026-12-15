import {expect, test} from "@playwright/test";
import {heading, openPage, openRestaurant} from "./restaurant";

// Navigation in the htmx-hono shell: index.html is the one URL; a menu link swaps #app for another page and keeps the
// URL, since no page has its own, so a reload shows the Restaurant page again. Uses the menu of index.html: adapt it
// when its pages change.

test("the menu links swap each page in place and keep the URL", async ({page}) => {
	await openRestaurant(page);
	await page.evaluate(() => ((window as any).__sameDocument = true));
	await openPage(page, "Tables");
	await expect(heading(page, "Restaurant")).toHaveCount(0);
	await openPage(page, "Kitchen");
	await expect(heading(page, "Tables")).toHaveCount(0);
	await openPage(page, "Restaurant");
	await expect(heading(page, "Kitchen")).toHaveCount(0);
	expect(new URL(page.url()).pathname).toBe("/");
	expect(await page.evaluate(() => (window as any).__sameDocument === true)).toBe(true);
});

test("a reload shows the Restaurant page, whatever page was open", async ({page}) => {
	await openRestaurant(page);
	await openPage(page, "Kitchen");
	await page.reload();
	await expect(heading(page, "Restaurant")).toBeVisible();
	await expect(heading(page, "Kitchen")).toHaveCount(0);
});
