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

// E2E_PORT and E2E_QUARKUS_PORT move the app under test off its usual ports, for example to run the suites of two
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

// The browser talks to the Front server (ui-hono) only; Quarkus runs behind it.
export const JAR_PORT = 8089; // the Front server, node ui-hono/dist/server.mjs
export const QUARKUS_JAR_PORT = 8090; // the packaged app behind it
export const DEV_PORT = 3000; // the Front server, npm run dev in ui-hono
export const QUARKUS_DEV_PORT = 8080; // quarkus.http.port of the dev profile
export const port = portFrom("E2E_PORT", mode === "jar" ? JAR_PORT : DEV_PORT);
export const quarkusPort = portFrom("E2E_QUARKUS_PORT", mode === "jar" ? QUARKUS_JAR_PORT : QUARKUS_DEV_PORT);

export const baseURL = `http://localhost:${port}`;
// The Front server's upstream: Quarkus, on the loopback address the prod profile binds to.
export const upstreamURL = `http://127.0.0.1:${quarkusPort}`;
// Answers 2xx once Quarkus is up: the Front server is started after it.
export const upstreamReadyURL = `${upstreamURL}/uiroute/ReservationPage`;
// A Page URL: answers 2xx once the Front server and Quarkus behind it are up. The webServer and the dev warm-up wait
// for it.
export const readyURL = `${baseURL}/restaurant`;
