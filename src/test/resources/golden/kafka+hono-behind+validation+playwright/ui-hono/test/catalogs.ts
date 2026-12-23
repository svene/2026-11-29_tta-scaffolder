import {readFileSync} from "node:fs";
import type {Catalogs} from "../src/catalogs";

/*
 * Message catalogs for the tests: en.json's codes, each with its language and code as the text, "de app.name", so a
 * test depends neither on the wording nor on the languages the project offers. `"&` is there to be escaped.
 */
const codes = Object.keys(JSON.parse(readFileSync(new URL("../../inbound-http-json-vm/src/main/messages/en.json", import.meta.url), "utf8")));

const catalog = (tag: string) => Object.fromEntries(codes.map((code) => [code, text(tag, code)]));

function text(tag: string, code: string): string {
	if (code === "common.error.answered") return `${tag} ${code} {$status}`;
	return code.startsWith("common.error.") ? `${tag} ${code} "&` : `${tag} ${code}`;
}

export const catalogs: Catalogs = new Map(["en", "de"].map((tag) => [tag, catalog(tag)]));
