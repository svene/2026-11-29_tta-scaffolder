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

// E2E_PORT moves the app under test off its usual port, for example to run the suites of two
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

export const JAR_PORT = 8089;
export const DEV_PORT = 8080; // quarkus.http.port of the dev profile
export const port = portFrom("E2E_PORT", mode === "jar" ? JAR_PORT : DEV_PORT);

export const baseURL = `http://localhost:${port}`;
// Answers 2xx once the app is up: the webServer and the dev warm-up wait for it.
export const readyURL = `${baseURL}/uiroute/ReservationPage`;
