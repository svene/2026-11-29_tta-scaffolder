import type {UserLanguage} from "./language";
import {createTranslator, type Translator} from "./translator";

/*
 * The User's language and its Message catalog, on the Render server: the language is the one of the request being
 * answered, so these functions work only while there is one.
 *
 * Nothing here imports from hono. This module and ui-hono each have their own copy of it, so a `getContext` imported
 * here would read another AsyncLocalStorage than the one the Render server fills, and never find the request.
 * The Render server hands in a function instead.
 */

type Catalogs = ReadonlyMap<string, Record<string, string>>;

let catalogs: Catalogs = new Map();
let requestLanguage = (): UserLanguage => {
	throw new Error("i18n: no Message catalogs yet. Call useCatalogs() first: the Render server does at startup, a unit test of a template in its setup");
};

/**
 * Called once, before the first text is asked for. A unit test of a template calls it in its setup:
 * `useCatalogs(catalogs, () => ({language: "en", formatTag: "en"}))`.
 *
 * @param all the Message catalogs by language tag, each complete
 * @param language the language of the request being answered; throws when there is none
 */
export function useCatalogs(all: Catalogs, language: () => UserLanguage): void {
	catalogs = all;
	requestLanguage = language;
	translators.clear();
}

/** One per language and format, kept for the messages it has parsed. */
const translators = new Map<string, Translator>();
/** The format's tag comes from a request header, so anyone can make up new ones. */
const MAX_TRANSLATORS = 100;

function translator(): Translator {
	const {language, formatTag} = requestLanguage();
	const key = `${language} ${formatTag}`;
	let found = translators.get(key);
	if (!found) {
		const messages = catalogs.get(language);
		if (!messages) throw new Error(`i18n: no Message catalog for "${language}"`);
		if (translators.size >= MAX_TRANSLATORS) translators.clear();
		found = createTranslator(messages, formatTag);
		translators.set(key, found);
	}
	return found;
}

/** The tags of the languages with a Message catalog. */
export const offered = (): readonly string[] => [...catalogs.keys()];

/** The tag of the language the request is answered in. */
export const shownLanguage = (): string => requestLanguage().language;

/** A language's name in that language: "Deutsch", "français". */
export const languageName = (tag: string): string => new Intl.DisplayNames([tag], {type: "language"}).of(tag) ?? tag;

/** The text of a Message code of en.json, in the User's language: `t("app.language")`. */
export const t: Translator["t"] = (code, ...params) => translator().t(code, ...params);

/** The text of a code the server sent; without a message for it, the server's English text, else the code. */
export const translate: Translator["translate"] = (code, params, englishText) =>
	translator().translate(code, params, englishText);

/** `1234` as "1,234", or as the User's language writes it. */
export const formatNumber: Translator["formatNumber"] = (n, options) => translator().formatNumber(n, options);

/**
 * An ISO 8601 instant as a date, or, with `{timeStyle: "medium"}`, as a time of day, "7:04:12 PM". The time zone is the
 * Render server's (its `TZ`): a request does not say the user's.
 */
export const formatDate: Translator["formatDate"] = (iso, options) => translator().formatDate(iso, options);
