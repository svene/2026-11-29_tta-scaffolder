import type {MiddlewareHandler} from "hono";
import {tryGetContext} from "hono/context-storage";
import {userLanguage, type UserLanguage} from "./inbound";

/** What the Render server keeps per request. */
export type Env = {Variables: {userLanguage: UserLanguage}};

/** Finds the User's language of each request: the `lang` cookie's, else the browser's (Accept-Language), else English. */
export function findLanguage(offered: readonly string[]): MiddlewareHandler<Env> {
	return async (c, next) => {
		const browser = acceptedLanguages(c.req.header("Accept-Language") ?? "");
		c.set("userLanguage", userLanguage(c.req.header("Cookie") ?? "", browser, offered));
		await next();
	};
}

/** The language of the request being answered, for infra/i18n.ts; Hono's contextStorage knows which one that is. */
export function requestLanguage(): UserLanguage {
	const c = tryGetContext<Env>();
	if (!c) {
		throw new Error("i18n: no request. t() and the formats work only while the Render server answers one, not when a module is loaded");
	}
	return c.var.userLanguage;
}

/**
 * The languages of an Accept-Language header, the preferred one first: by `q`, then in their order. `*`, `q=0` and
 * anything that is no language tag are left out; Intl would throw on the latter.
 */
export function acceptedLanguages(header: string): string[] {
	return header.split(",")
		.map((entry) => {
			const [tag, ...params] = entry.split(";").map((part) => part.trim());
			const q = params.find((param) => /^q=/i.test(param));
			return {tag, q: q ? Number(q.slice(2)) : 1};
		})
		.filter(({tag, q}) => q > 0 && isLanguageTag(tag))
		.sort((a, b) => b.q - a.q)
		.map(({tag}) => tag);
}

function isLanguageTag(tag: string): boolean {
	try {
		return Intl.getCanonicalLocales(tag).length === 1;
	} catch {
		return false;
	}
}
