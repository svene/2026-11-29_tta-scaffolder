import {readFileSync} from "node:fs";
import {join} from "node:path";

/** The Message catalogs by language tag, each complete: Message code to message. */
export type Catalogs = ReadonlyMap<string, Record<string, string>>;

/** Reads `<tag>.json` of each language. Throws if one is missing or unreadable, so the Render server does not start. */
export function readCatalogs(dir: string, tags: readonly string[]): Catalogs {
	return new Map(tags.map((tag) => {
		const file = join(dir, `${tag}.json`);
		try {
			return [tag, JSON.parse(readFileSync(file, "utf8"))];
		} catch (e) {
			throw new Error(`i18n: cannot read the Message catalog ${file}: ${(e as Error).message}`, {cause: e});
		}
	}));
}
