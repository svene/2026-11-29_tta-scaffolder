import {expect, Page, test} from "@playwright/test";
import {heading, openPage, restaurantURL} from "./restaurant";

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

const catalog = /\/i18n\/de-[A-Z0-9]+\.json$/;

test("without its Message catalog the page is in English and works", async ({page}) => {
	const warnings: string[] = [];
	page.on("console", (message) => {
		if (message.type() === "warning" && message.text().startsWith("i18n:")) warnings.push(message.text());
	});
	let documents = 0;
	page.on("request", (request) => {
		if (request.isNavigationRequest()) documents++;
	});
	await page.route(catalog, (route) => route.fulfill({status: 404}));

	await page.goto(restaurantURL);
	await expect(heading(page, "Restaurant")).toBeVisible();
	await expect(html(page)).toHaveAttribute("lang", "en");
	await expect(switcher(page)).toHaveAccessibleName("Language");
	await openPage(page, "Tables");
	expect(warnings).toHaveLength(1);
	expect(documents).toBe(1);
});
