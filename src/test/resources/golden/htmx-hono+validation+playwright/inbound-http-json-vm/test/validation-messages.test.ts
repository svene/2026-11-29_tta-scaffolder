import assert from "node:assert/strict";
import {readdirSync, readFileSync} from "node:fs";
import {dirname} from "node:path";
import {test} from "node:test";
import {fileURLToPath, pathToFileURL} from "node:url";

// The validation messages tta-i18n wrote to target/i18n (process-classes, before `npm test`), with the parameters the
// server sends on a violation and in a form's View model: the messages that need more than an attribute.

const sources = fileURLToPath(new URL("../src/main/java/", import.meta.url));
const file = readdirSync(sources, {recursive: true, encoding: "utf8"})
	.find((path) => /cross[\\/]htmlrender[\\/]infra[\\/]translator\.ts$/.test(path));
assert.ok(file, `no cross/htmlrender/infra/translator.ts in ${sources}`);
const {createTranslator} = await import(pathToFileURL(`${sources}${dirname(file)}/translator.ts`).href);

const translator = (tag: string) => createTranslator(
	JSON.parse(readFileSync(new URL(`../target/i18n/${tag}.json`, import.meta.url), "utf8")), tag);

test("DecimalMin reads inclusive and value", () => {
	const code = "jakarta.validation.constraints.DecimalMin.message";
	assert.equal(translator("de").translate(code, {inclusive: true, value: "0.01"}), "muss größer oder gleich 0.01 sein");
	assert.equal(translator("en").translate(code, {inclusive: false, value: "0.01"}), "must be greater than 0.01");
});

test("LuhnCheck reads the violation's validatedValue", () => {
	const code = "org.hibernate.validator.constraints.LuhnCheck.message";
	assert.match(translator("de").translate(code, {validatedValue: "79927398710", startIndex: 0}), /^die Prüfziffer für 79927398710 ist ungültig/);
});

test("DurationMin reads duration, ISO 8601, with :duration", () => {
	const code = "org.hibernate.validator.constraints.time.DurationMin.message";
	const params = {inclusive: true, duration: "PT1H30M", days: 0, hours: 1, minutes: 30, seconds: 0, millis: 0, nanos: 0};
	const inGerman = new (Intl as any).DurationFormat("de").format({hours: 1, minutes: 30});
	assert.equal(translator("de").translate(code, params), `muss größer sein als oder gleich ${inGerman}`);
});
