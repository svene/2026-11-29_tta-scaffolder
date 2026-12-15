import {expect, test} from "@playwright/test";
import {DECIDED, freeAllTables, heading, occupiedRow, openPage, requestTable, seatGuests, waiting} from "./restaurant";

// The table reservation, from the reservation slice of the htmx-hono UI: the Restaurant and Tables pages rendered in
// the browser from their envelopes, the browser-blocked and server-reported invalid input, a request that waits and is
// then seated or declined, guests that leave, and the history on the Tables page. Delete this spec with
// feature.reservation.

// The tables are shared by every test: each starts with all of them free, on the Restaurant page.
test.beforeEach(async ({page}) => {
	await freeAllTables(page);
});

test("the Restaurant page shows the form, no waiting request and no occupied table", async ({page}) => {
	await page.goto("http://localhost:8089/");
	await expect(heading(page, "Restaurant")).toBeVisible();
	await expect(page.getByRole("heading", {name: "Table reservation"})).toBeVisible();
	await expect(page.getByRole("heading", {name: "Occupied tables"})).toBeVisible();
	await expect(page.getByRole("button", {name: "Reserve table"})).toBeVisible();
	await expect(page.getByText("No requests waiting.")).toBeVisible();
	await expect(page.getByText("No table is occupied.")).toBeVisible();
	await expect(page.locator("#error-banner")).toBeHidden();
});

test("the browser blocks a field its constraints rule out, before any request", async ({page}) => {
	const posts: string[] = [];
	page.on("request", (r) => { if (r.method() === "POST") posts.push(r.url()); });
	await page.getByLabel("Name").fill("Bob");
	await page.getByLabel("Persons").fill("0"); // min=1, from @Positive or the hand-written constraints
	await page.getByRole("button", {name: "Reserve table"}).click();
	await expect(page.locator("#reservation-persons:user-invalid")).toHaveCount(1);
	expect(await page.getByLabel("Persons").evaluate((e: HTMLInputElement) => e.validity.rangeUnderflow)).toBe(true);
	expect(posts).toEqual([]);
});

test("a field the server rejects shows its problem detail natively and keeps the input", async ({page}) => {
	await page.getByLabel("Name").fill("   "); // passes `required`; only the server knows it is blank
	await page.getByLabel("Persons").fill("2");
	await Promise.all([
		page.waitForResponse((r) => r.request().method() === "POST" && r.status() === 400),
		page.getByRole("button", {name: "Reserve table"}).click(),
	]);
	const name = page.getByLabel("Name");
	await expect.poll(() => name.evaluate((e: HTMLInputElement) => e.validationMessage)).toBe("must not be blank");
	await expect(page.locator("#reservation-name:user-invalid")).toHaveCount(1);
	await expect(name).toHaveValue("   ");
	await expect(page.locator("#error-banner")).toBeHidden();
	await name.fill("Bob"); // the next edit clears the server's message
	expect(await name.evaluate((e: HTMLInputElement) => e.validationMessage)).toBe("");
});

test("a request waits, then the guests get the smallest free table that fits", async ({page}) => {
	const name = `Miller ${Date.now()}`; // the history outlives a test: unique per run
	await requestTable(page, name, 3);
	await expect(page.getByLabel("Name")).toHaveValue(""); // the form re-fetches empty
	await expect(page.getByLabel("Persons")).toHaveValue("");
	await expect(waiting(page, name)).toHaveText(new RegExp(`^Waiting: ${name}, 3 persons, waiting \\d+ s$`));
	// Tables 3 and 4 have 4 seats; the lower number wins.
	const row = occupiedRow(page, name, 3);
	await expect(row).toContainText(`Table 3 (4 seats): ${name}, 3 persons`, {timeout: DECIDED});
	await expect(waiting(page, name)).toHaveCount(0);
	await expect(page.locator('[data-booking-state="confirmed"]')).toHaveCount(1);
	await expect(page.getByText("No table is occupied.")).toHaveCount(0);
});

test("a request no table can seat is declined, shown once and kept in the history", async ({page}) => {
	const name = `Large ${Date.now()}`;
	await requestTable(page, name, 7); // the largest table has 6 seats
	await expect(waiting(page, name)).toBeVisible();
	const declined = page.locator('[data-booking-state="declined"]');
	await expect(declined).toHaveText("No table free for 7", {timeout: DECIDED});
	await expect(waiting(page, name)).toHaveCount(0);
	await expect(page.getByText("No table is occupied.")).toBeVisible();
	await openPage(page, "Tables");
	const history = page.locator("#reservation-history tr").filter({hasText: name});
	await expect(history).toContainText(`${name}, 7 persons: declined`);
	await expect(history).toContainText("no table free");
});

test("the Tables page lists the five tables with their seats and who sits there", async ({page}) => {
	const name = `Fischer ${Date.now()}`;
	await seatGuests(page, name, 2);
	await openPage(page, "Tables");
	await expect(page.locator("#tables li")).toHaveText([
		new RegExp(`^Table 1 \\(2 seats\\): ${name}, 2 persons$`),
		"Table 2 (2 seats): free",
		"Table 3 (4 seats): free",
		"Table 4 (4 seats): free",
		"Table 5 (6 seats): free",
	]);
	await expect(page.locator("#reservation-history tr").filter({hasText: name})).toContainText("table 1 since");
});

test("guests leaving frees the table and the next guests get it again", async ({page}) => {
	const name = `Weber ${Date.now()}`;
	const {row} = await seatGuests(page, name, 3);
	await expect(row).toContainText("Table 3 (4 seats)");
	await row.getByRole("button", {name: "Guests leave"}).click();
	await expect(row).toHaveCount(0);
	await expect(page.getByText("No table is occupied.")).toBeVisible();
	await openPage(page, "Tables");
	await expect(page.locator("#tables-row-3")).toHaveText("Table 3 (4 seats): free");
	await expect(page.locator("#reservation-history tr").filter({hasText: name})).toContainText("table 3,");
	await openPage(page, "Restaurant");
	const next = `Schulz ${Date.now()}`;
	await seatGuests(page, next, 3);
	await expect(occupiedRow(page, next, 3)).toContainText("Table 3 (4 seats)");
});
