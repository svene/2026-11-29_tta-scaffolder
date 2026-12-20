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
