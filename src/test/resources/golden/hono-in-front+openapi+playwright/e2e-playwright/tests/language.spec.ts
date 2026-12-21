import {expect, Page, test} from "@playwright/test";
import {restaurantURL} from "./restaurant";

// The User's language: the browser's, until one is chosen in the switcher of the navbar. The other specs run in English
// (playwright.config.ts); this browser prefers German.
test.use({locale: "de-DE"});

const html = (page: Page) => page.locator("html");
/** Found by its place, not its label, which is in the User's language. */
const switcher = (page: Page) => page.getByRole("navigation").getByRole("combobox");

test("the page is in the browser's language until the switcher's choice wins", async ({page, context}) => {
	await page.goto(restaurantURL);
	await expect(html(page)).toHaveAttribute("lang", "de");
	await expect(switcher(page)).toHaveAccessibleName("Sprache");
	await expect(switcher(page).getByRole("option", {selected: true})).toHaveText("Deutsch");

	await Promise.all([page.waitForEvent("load"), switcher(page).selectOption("en")]);
	await expect(html(page)).toHaveAttribute("lang", "en");
	await expect(switcher(page)).toHaveAccessibleName("Language");
	await expect(switcher(page).getByRole("option", {selected: true})).toHaveText("English");
	const cookie = (await context.cookies()).find(({name}) => name === "lang");
	expect(cookie).toMatchObject({value: "en", path: "/", sameSite: "Lax", httpOnly: false});

	await Promise.all([page.waitForEvent("load"), switcher(page).selectOption("de")]);
	await expect(switcher(page)).toHaveAccessibleName("Sprache");
});

/** The menu link to a page, found by its German name. */
const menuLink = (page: Page, name: string) => page.getByRole("navigation").getByRole("link", {name, exact: true});

test("a German browser gets the pages, their Menu and their titles in German", async ({page}) => {
	await page.goto(restaurantURL);
	await expect(html(page)).toHaveAttribute("lang", "de");
	await expect(page.getByRole("heading", {name: "Tischreservierung"})).toBeVisible();
	await expect(menuLink(page, "Tische")).toBeVisible();
	await expect(menuLink(page, "Küche")).toBeVisible();
	await expect(page).toHaveTitle(/^Restaurant - /);

	// A boosted navigation swaps the page in: the document stays, still German, and the title follows.
	await page.evaluate(() => ((window as unknown as {stayed: boolean}).stayed = true));
	await menuLink(page, "Tische").click();
	await expect(page.getByRole("heading", {name: "Tische", exact: true, level: 1})).toBeVisible();
	await expect(page).toHaveTitle(/^Tische - /);
	await expect(html(page)).toHaveAttribute("lang", "de");
	expect(await page.evaluate(() => (window as unknown as {stayed?: boolean}).stayed)).toBe(true);
});

test("a booking is worded and formatted in German", async ({page}) => {
	const name = `Schmidt-${Date.now()}`;
	await page.goto(restaurantURL);
	await page.getByLabel("Name").fill(name);
	await page.getByLabel("Personen").fill("1");
	await page.getByRole("button", {name: "Tisch reservieren"}).click();
	await expect(page.locator('[data-booking-state="waiting"]').filter({hasText: name}))
		.toHaveText(new RegExp(`^Wartet: ${name}, 1 Person, seit \\d+ s$`));

	await menuLink(page, "Tische").click();
	const row = page.locator("#reservation-history tbody tr").filter({hasText: `${name}, 1 Person`});
	await expect(row).toHaveCount(1);
	// The time of the request, as Germans write it: 24 hours, no AM or PM.
	await expect(row.locator("td").first()).toHaveText(/^\d{1,2}:\d{2}:\d{2}$/);
});
