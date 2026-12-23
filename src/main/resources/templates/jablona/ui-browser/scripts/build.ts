import {createHash} from "node:crypto";
import {cpSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync} from "node:fs";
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
 *
 * With --watch (npm run dev, next to quarkus:dev and after a build) it goes on: a change in browser/ gives a new version
 * next to the old one. Quarkus watches asset-version.txt, restarts, and the open page reloads (QuarkusDevReload).
 */
const watch = process.argv.includes("--watch");
const root = fileURLToPath(new URL("..", import.meta.url));
const dist = join(root, "dist");
const assetsDir = join(dist, "assets");
const web = join(dist, "web");
const versionFile = join(web, "htmlrender/asset-version.txt");

// The version of the build before --watch, without its hash: the same content keeps its URL, and no page reloads.
const base = watch && existsSync(versionFile)
	? readFileSync(versionFile, "utf8").replace(/-[0-9a-f]{10}$/, "")
	: process.env.ASSET_VERSION || "dev";

rmSync(watch ? assetsDir : dist, {recursive: true, force: true});
cpSync(join(root, "static"), assetsDir, {recursive: true});
const bundle: esbuild.BuildOptions = {
	entryPoints: [join(root, "browser/main.ts")],
	bundle: true,
	platform: "browser",
	format: "iife",
	minify: true,
	sourcemap: true,
	outfile: join(assetsDir, "js/front.js"),
	logLevel: "warning",
};
if (watch) {
	const context = await esbuild.context({
		...bundle,
		plugins: [{
			name: "publish",
			setup: (build) => build.onEnd((result) => {
				if (result.errors.length === 0) publish();
			}),
		}],
	});
	await context.watch();
} else {
	await esbuild.build(bundle);
	publish();
	rmSync(assetsDir, {recursive: true});
}

/** Copies the assets to the URL of their version, then names the version: whoever reads it finds the assets. */
function publish(): void {
	const version = watch || base === "dev" || base.endsWith("-SNAPSHOT") ? `${base}-${hashOf(assetsDir)}` : base;
	if (!existsSync(versionFile) || readFileSync(versionFile, "utf8") !== version) {
		cpSync(assetsDir, join(web, "META-INF/resources/assets", version), {recursive: true});
		mkdirSync(join(web, "htmlrender"), {recursive: true});
		writeFileSync(versionFile, version);
	}
	console.log(`ui-browser built: dist/web/, asset version ${version}`);
}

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
