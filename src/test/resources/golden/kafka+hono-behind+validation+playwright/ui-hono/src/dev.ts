import {join} from "node:path";
import * as esbuild from "esbuild";
import {serveRender} from "./server";
import {browserBundle, copyStatic, messageCatalogs, root} from "../scripts/bundles";

/**
 * The dev loop's Render server (npm run dev), next to `./mvnw quarkus:dev`, which the browser talks to. tsx watch
 * restarts it on a change to ui-hono or to the templates or message files in inbound-http-json-vm; esbuild rebuilds the
 * browser bundle into dist/dev/assets on a change to browser/. Either way the id on /health changes, and Quarkus, which
 * polls it and serves those assets (RenderServerDevReload), tells the open pages to reload.
 */
const port = Number(process.env.PORT ?? 3000);
const assetsDir = join(root, "dist/dev/assets");
let devId = String(Date.now());

const catalogs = messageCatalogs();
copyStatic(assetsDir);
const context = await esbuild.context({
	...browserBundle(join(assetsDir, "js/front.js")),
	minify: false,
	plugins: [{
		name: "dev-reload",
		setup: (build) => build.onEnd((result) => {
			if (result.errors.length === 0) devId = String(Date.now());
		}),
	}],
});
await context.watch();

const server = serveRender({port, hostname: "127.0.0.1", version: "dev", catalogs, devId: () => devId});
console.log(`Render server (dev) on http://127.0.0.1:${port}, languages ${[...catalogs.keys()].join(", ")}`);

for (const signal of ["SIGINT", "SIGTERM"] as const) {
	process.on(signal, async () => {
		await context.dispose();
		server.close();
		process.exit(0);
	});
}
