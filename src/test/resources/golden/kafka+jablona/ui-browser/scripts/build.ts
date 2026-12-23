import {createHash} from "node:crypto";
import {cpSync, mkdirSync, readdirSync, readFileSync, renameSync, rmSync, writeFileSync} from "node:fs";
import {join, relative} from "node:path";
import {fileURLToPath} from "node:url";
import * as esbuild from "esbuild";

/*
 * Builds dist/web/ (npm run build, run by Maven), which app-server packages: htmx, Bulma and the browser bundle under
 * META-INF/resources/assets/<version>/, which Quarkus serves, and htmlrender/asset-version.txt, from which the shell
 * takes the version. Nothing here runs in production.
 *
 * The version comes from Maven (ASSET_VERSION = ${project.version}). A SNAPSHOT changes without a version change, so a
 * hash of the assets is appended to it: the URLs change whenever the content does.
 */
const root = fileURLToPath(new URL("..", import.meta.url));
const dist = join(root, "dist");
const assetsDir = join(dist, "assets");
rmSync(dist, {recursive: true, force: true});
cpSync(join(root, "static"), assetsDir, {recursive: true});
await esbuild.build({
	entryPoints: [join(root, "browser/main.ts")],
	bundle: true,
	platform: "browser",
	format: "iife",
	minify: true,
	sourcemap: true,
	outfile: join(assetsDir, "js/front.js"),
	logLevel: "warning",
});

let version = process.env.ASSET_VERSION || "dev";
if (version === "dev" || version.endsWith("-SNAPSHOT")) version += "-" + hashOf(assetsDir);

const web = join(dist, "web");
mkdirSync(join(web, "META-INF/resources/assets"), {recursive: true});
renameSync(assetsDir, join(web, "META-INF/resources/assets", version));
mkdirSync(join(web, "htmlrender"));
writeFileSync(join(web, "htmlrender/asset-version.txt"), version);
console.log(`ui-browser built: dist/web/, asset version ${version}`);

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
