import {existsSync, mkdirSync, readFileSync, rmSync, writeFileSync} from "node:fs";
import {basename, dirname, join} from "node:path";
import * as esbuild from "esbuild";

/*
 * Builds the browser bundle and the shell that loads it: `npm run build` (run by Maven), and `npm run watch`, which
 * rebuilds on each change of a template or of the shell.
 *
 * The bundle's name holds the Bundle version, a hash of its content: hx-hono-<hash>.js. So a browser may keep the file
 * for good (BundleCaching), and a page load after a deploy never gets an old one. The shell's source names
 * /js/hono/hx-hono.js; the copy written here, the one Shell.java serves, names the hashed file. The source lies outside
 * src/main/resources: Maven, an IDE or Quarkus dev mode would copy it over this one, without the hash.
 */
const classes = "target/classes";
const bundleDir = `${classes}/META-INF/resources/js/hono`;
const shellSource = "src/main/shell/index.html";
const shell = `${classes}/shell/index.html`;
const unhashed = "/js/hono/hx-hono.js";

const watch = process.argv.includes("--watch");

/** After each build, and last: JsBundleWatcher takes a newer shell as the sign that a new bundle is there. */
const writeShell = {
	name: "write-shell",
	setup(build) {
		// The shell counts as a file of the bundle, so --watch rebuilds when it changes.
		build.onResolve({filter: /\/main\.ts$/}, ({kind, path, resolveDir}) =>
			kind === "entry-point" ? {path: join(resolveDir, path), watchFiles: [join(resolveDir, shellSource)]} : undefined);
		build.onEnd(({errors, metafile}) => {
			if (errors.length > 0) return;
			const bundle = Object.keys(metafile.outputs).find((file) => file.endsWith(".js"));
			const parts = readFileSync(shellSource, "utf8").split(`"${unhashed}"`);
			if (parts.length !== 2) {
				return {errors: [{text: `${shellSource} must load "${unhashed}" exactly once, not ${parts.length - 1} times`}]};
			}
			const html = parts.join(`"/js/hono/${basename(bundle)}"`);
			if (existsSync(shell) && readFileSync(shell, "utf8") === html) return;
			mkdirSync(dirname(shell), {recursive: true});
			writeFileSync(shell, html);
		});
	},
};

const options = {
	entryPoints: [{in: "src/main/java/org/acme/shop/cross/htmlrender/app/main.ts", out: "hx-hono"}],
	entryNames: "[name]-[hash]",
	outdir: bundleDir,
	bundle: true,
	platform: "browser",
	format: "iife",
	minify: !watch,
	sourcemap: true,
	metafile: true,
	logLevel: "info",
	plugins: [writeShell],
};

// Bundles of earlier builds have other names, so nothing overwrites them: without this they would end up in the jar.
rmSync(bundleDir, {recursive: true, force: true});
if (watch) {
	await (await esbuild.context(options)).watch();
} else {
	await esbuild.build(options).catch(() => process.exit(1)); // esbuild has printed the errors
}
