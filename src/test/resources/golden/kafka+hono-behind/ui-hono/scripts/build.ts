import {createHash} from "node:crypto";
import {mkdirSync, readdirSync, readFileSync, renameSync, rmSync, writeFileSync} from "node:fs";
import {join, relative} from "node:path";
import * as esbuild from "esbuild";
import {browserBundle, copyStatic, messageCatalogs, root} from "./bundles";

/*
 * The production build (npm run build, run by Maven): dist/web/ (htmx, Bulma, the browser bundle, for app-server's jar),
 * dist/i18n/<tag>.json (the Message catalogs) and dist/server.mjs, the Render server bundled with its dependencies, so
 * `node dist/server.mjs` needs no node_modules.
 *
 * The asset version comes from Maven (ASSET_VERSION = ${project.version}). A SNAPSHOT changes without a version
 * change, so a hash of the assets is appended to it: the URLs change whenever the content does.
 */
const dist = join(root, "dist");
const assetsDir = join(dist, "assets");
const i18nDir = join(dist, "i18n");
const catalogs = messageCatalogs();
rmSync(dist, {recursive: true, force: true});
mkdirSync(i18nDir, {recursive: true});
for (const [tag, catalog] of catalogs) writeFileSync(join(i18nDir, `${tag}.json`), JSON.stringify(catalog));
copyStatic(assetsDir);
await esbuild.build(browserBundle(join(assetsDir, "js/front.js")));

let version = process.env.ASSET_VERSION || "dev";
if (version.endsWith("-SNAPSHOT")) version += "-" + hashOf(assetsDir);

// Quarkus serves the assets: app-server packages dist/web, and with it META-INF/resources/assets/<version>/.
const web = join(dist, "web/META-INF/resources/assets");
mkdirSync(web, {recursive: true});
renameSync(assetsDir, join(web, version));

await esbuild.build({
	entryPoints: [join(root, "src/main.ts")],
	bundle: true,
	platform: "node",
	format: "esm",
	target: "node22",
	outfile: join(dist, "server.mjs"),
	define: {
		__ASSET_VERSION__: JSON.stringify(version),
		__I18N_TAGS__: JSON.stringify([...catalogs.keys()]),
	},
	sourcemap: true,
	logLevel: "warning",
});
console.log(`ui-hono built: dist/server.mjs, dist/i18n/ and dist/web/, asset version ${version}`);

function hashOf(dir: string): string {
	const hash = createHash("sha256");
	const files = readdirSync(dir, {recursive: true, withFileTypes: true})
		.filter((entry) => entry.isFile())
		.map((entry) => relative(dir, join(entry.parentPath, entry.name)))
		.sort();
	for (const file of files) {
		hash.update(file);
		hash.update(readFileSync(join(dir, file)));
	}
	return hash.digest("hex").slice(0, 10);
}
