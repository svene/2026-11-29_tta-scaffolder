// The server the suite runs against, chosen by E2E_SERVER:
// - dev (default here): start quarkus:dev, or reuse a running one outside CI. The order slice needs a Kafka broker,
//   which Dev Services starts in dev mode only.
// - jar: build, then start the packaged app fresh on its own port. Needs kafka.bootstrap.servers pointing at a broker.
const modes = ["jar", "dev"] as const;
export type Mode = (typeof modes)[number];

const requested = process.env.E2E_SERVER ?? "dev";
if (!(modes as readonly string[]).includes(requested)) {
	throw new Error(`E2E_SERVER=${requested}: expected one of ${modes.join(", ")}`);
}
export const mode = requested as Mode;

// E2E_PORT and E2E_RENDER_PORT move the app under test off its usual ports, for example to run the suites of two
// projects side by side. The config starts the app on the port read here, so the two always match.
function portFrom(name: string, usual: number): number {
	const value = process.env[name];
	if (value === undefined) {
		return usual;
	}
	const port = Number(value);
	if (!Number.isInteger(port) || port < 1 || port > 65535) {
		throw new Error(`${name}=${value}: expected a port number`);
	}
	return port;
}

// The browser talks to Quarkus only, which calls the Render server (ui-hono).
export const JAR_PORT = 8089; // the packaged app
export const RENDER_JAR_PORT = 8090; // the Render server behind it, node ui-hono/dist/server.mjs
export const DEV_PORT = 8080; // quarkus.http.port of the dev profile
export const RENDER_DEV_PORT = 3000; // the Render server, npm run dev in ui-hono
export const port = portFrom("E2E_PORT", mode === "jar" ? JAR_PORT : DEV_PORT);
export const renderPort = portFrom("E2E_RENDER_PORT", mode === "jar" ? RENDER_JAR_PORT : RENDER_DEV_PORT);

export const baseURL = `http://localhost:${port}`;
export const renderURL = `http://127.0.0.1:${renderPort}`;
// Answers 2xx once the Render server is up: Quarkus is started after it.
export const renderReadyURL = `${renderURL}/health`;
// A Page URL: answers 2xx once Quarkus is up. The webServer and the dev warm-up wait for it.
export const readyURL = `${baseURL}/restaurant`;
