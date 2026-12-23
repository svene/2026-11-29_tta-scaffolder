import {cpSync, mkdirSync} from "node:fs";
import {dirname, join} from "node:path";
import {fileURLToPath} from "node:url";
import type * as esbuild from "esbuild";
import {mergeCatalogs, type Catalog} from "../../inbound-http-json-vm/catalogs";

/** What the production build (scripts/build.ts) and the dev server (src/dev.ts) share. */
export const root = join(dirname(fileURLToPath(import.meta.url)), "..");

/** htmx and Bulma, vendored under static/, into the assets directory. */
export function copyStatic(assetsDir: string): void {
	mkdirSync(assetsDir, {recursive: true});
	cpSync(join(root, "static"), assetsDir, {recursive: true});
}

/**
 * The Message catalogs by BCP 47 tag, merged from the sources in inbound-http-json-vm. Prints the warnings; a message
 * that fails the checks is an error.
 */
export function messageCatalogs(): Map<string, Catalog> {
	const {byTag, errors, warnings} = mergeCatalogs(join(root, "target/i18n"));
	for (const warning of warnings) console.log(`[WARNING] ${warning}`);
	if (errors.length > 0) throw new Error(`Message catalogs:\n- ${errors.join("\n- ")}`);
	return byTag;
}

/** The browser bundle: browser/main.ts and what it imports, one IIFE. */
export function browserBundle(outfile: string): esbuild.BuildOptions {
	return {
		entryPoints: [join(root, "browser/main.ts")],
		bundle: true,
		platform: "browser",
		format: "iife",
		minify: true,
		sourcemap: true,
		outfile,
		logLevel: "warning",
	};
}
