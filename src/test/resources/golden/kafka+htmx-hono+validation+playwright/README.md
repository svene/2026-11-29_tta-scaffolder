# shop

A Quarkus multi-module project. The runnable application is the `app-server` module.

## Build and run

Pick up the pinned JDK with `sdk env` (see `.sdkmanrc`), then:

```sh
./mvnw verify                                       # build and run all tests
./mvnw quarkus:dev -pl app-server -am               # dev mode with live reload
java -jar app-server/target/quarkus-app/quarkus-run.jar   # run the packaged app
```

## Architecture

Hexagonal architecture in the Triptych variant: one Maven module per direction and technology (`core`, `inbound-*`, `outbound-*`, `app-server`), packages cut into `feature.<x>` and `cross.<y>`, roles `*Handler`, `*SPI`, `*Receiver`, `*Service`. `ArchitectureTest` in `app-server` enforces the rules the module graph cannot.

- [Triptych concepts](https://github.com/svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech/blob/b2f849396eb60a3aae38918c7fab3033c93bb1d9/concepts.md)
- [Hexagonal → Triptych naming](https://github.com/svene/2026-07-03_quarkus_triptych-architecture-demo-sm/blob/bab55362b7d2d8cbbae539e7e1e8f9ff6e0075af/readme.md#L7-L11)
- [htmx + Hono frontend](https://github.com/svene/2026-09-03_hypermedia-quarkus-browser-hono/blob/5b8da7f0d12eb125fd07c5138453c7b896d09a5a/architecture.md): `inbound-http-json-vm` answers `{route, vm}` envelopes; Hono templates render them in the browser; Java view models, route names and mutation URLs are generated into TypeScript, so a mismatch breaks `mvn verify`
- [Kafka messaging](docs/kafka-messaging.md): the order slice's round trip through topic `orders`: `outbound-kafka` publishes, `inbound-kafka` consumes; when to send with an `Emitter` and when with a plain `KafkaProducer`
- [Input validation](https://github.com/svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech/blob/b2f849396eb60a3aae38918c7fab3033c93bb1d9/docs/architecture/validation.md): "parse, don't validate"; `ValidationArchitectureTest` in `app-server` keeps inbound adapters on `parse(...)`
- [Playwright end-to-end tests](https://github.com/svene/2026-09-03_hypermedia-quarkus-browser-hono/blob/5b8da7f0d12eb125fd07c5138453c7b896d09a5a/development.md#end-to-end-tests): `e2e-playwright/` is its own npm project; `npm test` there builds and starts the app, then drives Chromium against it (`quarkus:dev` by default, since Kafka comes from Dev Services; `E2E_SERVER=jar` for the packaged app)
