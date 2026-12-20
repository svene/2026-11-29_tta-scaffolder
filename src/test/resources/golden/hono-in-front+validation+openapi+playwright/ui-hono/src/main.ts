import {fileURLToPath} from "node:url";
import {readCatalogs} from "./catalogs";
import {serveFront} from "./server";

/** Set by the build (scripts/build.ts): the version in every asset URL. */
declare const __ASSET_VERSION__: string;
/** Set by the build: the languages with a Message catalog, dist/i18n/<tag>.json. */
declare const __I18N_TAGS__: string[];

/**
 * The production entry, bundled into dist/server.mjs next to dist/assets/ and dist/i18n/. Listens on
 * HOST:PORT (default 0.0.0.0:3000) and passes on to UPSTREAM (default http://127.0.0.1:8080, Quarkus in the same pod or on the same host).
 * TRUSTED_PROXIES (default: none) names the proxies in front of it, e.g. an Ingress: FrontOptions.trustedProxies.
 */
const port = Number(process.env.PORT ?? 3000);
const hostname = process.env.HOST ?? "0.0.0.0";
const upstream = process.env.UPSTREAM ?? "http://127.0.0.1:8080";
const trustedProxies = process.env.TRUSTED_PROXIES;

const catalogs = readCatalogs(fileURLToPath(new URL("./i18n", import.meta.url)), __I18N_TAGS__);

const server = serveFront({
	port,
	hostname,
	upstream,
	trustedProxies,
	version: __ASSET_VERSION__,
	assetsDir: fileURLToPath(new URL("./assets", import.meta.url)),
	immutable: true,
	catalogs,
});
console.log(`Front server on http://${hostname}:${port}, assets ${__ASSET_VERSION__}, languages ${__I18N_TAGS__.join(", ")}, upstream ${upstream}`);

/*
 * As a container's first process, Node gets no default handling of SIGTERM: without this the pod's stop would wait for
 * the kill at the end of its grace period. Requests under way are finished; an open /ui-events stream does not end by
 * itself, so after 5 s the process ends anyway.
 */
process.once("SIGTERM", () => {
	server.close(() => process.exit(0));
	setTimeout(() => process.exit(0), 5_000).unref();
});
