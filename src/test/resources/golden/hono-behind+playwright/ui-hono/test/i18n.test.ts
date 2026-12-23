import assert from "node:assert/strict";
import {mkdtempSync, rmSync, writeFileSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
import {test} from "node:test";
import {readCatalogs} from "../src/catalogs";
import {t, useCatalogs} from "../src/inbound";
import {acceptedLanguages, requestLanguage} from "../src/language";
import {catalogs} from "./catalogs";

// The Message catalogs and the request's language, without a Render server: server.test.ts has the answers.

// First: the tests after it call useCatalogs(), which stays in effect.
test("t without useCatalogs throws and names the cause", () => {
	assert.throws(() => t("app.name"), /i18n: no Message catalogs yet\. Call useCatalogs\(\) first/);
});

test("t outside a request throws and names the cause", () => {
	useCatalogs(catalogs, requestLanguage);
	assert.throws(() => t("app.name"), /i18n: no request\./);
});

test("a unit test of a template sets the language itself", () => {
	useCatalogs(catalogs, () => ({language: "en", formatTag: "en"}));
	assert.equal(t("app.name"), "en app.name");
});

test("Accept-Language is read by q, then in its order", () => {
	assert.deepEqual(acceptedLanguages("de-CH,de;q=0.9,en;q=0.8"), ["de-CH", "de", "en"]);
	assert.deepEqual(acceptedLanguages("en;q=0.5, fr ; q=0.7, de"), ["de", "fr", "en"]);
	assert.deepEqual(acceptedLanguages("de, *;q=0.1, en;q=0"), ["de"]);
	assert.deepEqual(acceptedLanguages("not_a_tag, de;q=x, , en"), ["en"]);
	assert.deepEqual(acceptedLanguages(""), []);
});

test("a Message catalog that is missing or unreadable stops the start", () => {
	const dir = mkdtempSync(join(tmpdir(), "ui-hono-i18n-"));
	try {
		writeFileSync(join(dir, "en.json"), `{"app.name": "shop"}`);
		writeFileSync(join(dir, "fr.json"), "{");
		assert.deepEqual([...readCatalogs(dir, ["en"])], [["en", {"app.name": "shop"}]]);
		assert.throws(() => readCatalogs(dir, ["en", "de"]), /cannot read the Message catalog .*de\.json/);
		assert.throws(() => readCatalogs(dir, ["en", "fr"]), /cannot read the Message catalog .*fr\.json/);
	} finally {
		rmSync(dir, {recursive: true, force: true});
	}
});
