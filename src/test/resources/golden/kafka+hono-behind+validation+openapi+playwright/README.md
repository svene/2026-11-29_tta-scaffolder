# shop

A Quarkus multi-module project. The runnable application is the `app-server` module.

## Build and run

Pick up the pinned JDK with `sdk env` (see `.sdkmanrc`).

Build and run all tests:

```sh
./mvnw verify
```

Dev mode with live reload:

```sh
./mvnw quarkus:dev -pl app-server -am
```

For the HTML pages the Render server must run too. Build once, then start it in a second terminal and open http://localhost:8080:

```sh
./mvnw package       # once: the build generates TypeScript that ui-hono imports
cd ui-hono
npm run dev
```

The open page reloads on a change to a template, a message file or the browser bundle, and to a Java class of
`inbound-http-json-vm`. After a change to a Java class of another module, reload it by hand.

After adding a **new** class to a module other than `app-server` (for example a Handler or a record in `core`), restart
dev mode. Since Quarkus 3.34 the live reload does not see such a class: if anything loads it at startup, the reload
fails with `ClassNotFoundException` and every request answers 500 until the restart. Changes to existing classes, and
new classes in `app-server`, reload fine.

Run the packaged app:

```sh
java -jar app-server/target/quarkus-app/quarkus-run.jar
```

and next to it the Render server, on port 3000, which Quarkus calls:

```sh
node ui-hono/dist/server.mjs
```

Then open http://localhost:8080. `curl localhost:8080/tables` shows the JSON envelope of a page, and
`curl -H 'Accept: text/html' localhost:8080/tables` its HTML.

## Messages and languages

The texts of the user interface are in `inbound-http-json-vm/src/main/messages/<tag>.json`, one flat file per language, named by its BCP 47 tag (`de.json`, `pt-BR.json`): Message code to message in [MessageFormat 2](https://messageformat.unicode.org). English is always offered; `en.json` defines the codes. Codes are `<slice>.<component>.<element>`, with `common.` for text several slices share and `app.` for the frame. `de.json` is the worked example of a further language: adding one is one JSON file, a copy of `de.json` translated; delete `de.json` to remove German. A project that deletes `de.json` deletes `e2e-playwright/tests/language.spec.ts` too, or changes it to a language of its own; no further language needs a spec.

Every text of the pages is a Message code: `t("reservation.form.submit")`, never an English default in a template. Plurals and choices are in the message, `.input {$persons :integer} .match $persons one {{{$persons} person}} * {{{$persons} persons}}`, and so are the numbers and times of a sentence (`{$since :time precision=second}`); a bare value takes `formatNumber` or `formatDate`. A status picks one code per status, each written out, so the build sees every code. A page's title is a Message code too: `app/pages.ts` holds it, a misspelt one fails `tsc`, and the Menu and the document title show it translated.

The User's language is the one of the `lang` cookie, else the first of the browser's languages (`Accept-Language`) that has a Message catalog, else English. The switcher in the navbar sets the cookie for a year and loads the page again; input not yet sent is lost. Numbers and dates take the region of the browser's language: with `de-CH` the texts come from `de.json` and the numbers are Swiss. The Render server translates each request; pages are answered with `Cache-Control: private`, and `Vary` names the cookie and `Accept-Language`. The few texts the browser bundle shows itself come with the page, as attributes of `#error-banner`. The Render server reads the catalogs at startup and does not start without one of them. Problem details keep their English `detail`; each violation is shown in the User's language.

Templates get their texts from `infra/i18n.ts`: `t("app.language")` is checked by the compiler, `translate(code, params, english)` is for codes the server sends. A message is plain text, never HTML. These functions work only while a request is answered: called when a module is loaded, they throw. A unit test of a template calls `useCatalogs(catalogs, () => ({language: "en", formatTag: "en"}))` in its setup.

The build merges a complete Message catalog per language (`inbound-http-json-vm/catalogs.ts`). A message comes from the language's file, else from the project's `ValidationMessages*.properties`, else from Hibernate Validator, else it is the English one. The project's own constraint messages, such as `org.acme.shop.Number.message`, have their English text in `core`'s `ValidationMessages.properties` and their translations in the language's file. A region adds to its language: `pt-BR.json` needs only what differs from `pt.json`. The Render server's build writes them to `ui-hono/dist/i18n/<tag>.json`. The codes are generated into TypeScript from `en.json` (`message-codes.ts`).

- The build **fails** on a message that is not valid MessageFormat 2, on a parameter the English message does not have, and on a code in a translation that does not exist in English or in the validation messages.
- It **warns** of codes a translation lacks, which are shown in English, and of codes in `en.json` that no TypeScript or Java source names. The latter is fine for a code put together at runtime.

In dev mode `npm run dev` in `ui-hono` picks up changed and new message files. After adding or renaming a code in `en.json`, run `./mvnw verify` once, which generates `message-codes.ts`. The same goes for a changed `ValidationMessages*.properties`: Maven writes the validation messages to `ui-hono/target/i18n`, and Quarkus dev mode does not.

## Run on Kubernetes

`kubernetes/deployment.yaml` is an example to adapt: one pod with two containers, Quarkus (`app-server`) and the Render server (`ui-hono`), and a Service, which sends every request to Quarkus. It needs Kubernetes 1.30 or later (`preStop.sleep`).

To try it on your machine you need Docker, [k3d](https://k3d.io) and `kubectl`. Set `KAFKA_BOOTSTRAP_SERVERS` in the manifest first, to a broker the cluster can reach: without one the pod does not become ready. Build the two images, load them into a local cluster and deploy:

```sh
./mvnw package
docker build -f app-server/src/main/docker/Dockerfile.jvm -t shop-app-server:1.0.0-SNAPSHOT app-server
docker build -t shop-ui-hono:1.0.0-SNAPSHOT ui-hono

k3d cluster create tta-demo
k3d image import shop-app-server:1.0.0-SNAPSHOT shop-ui-hono:1.0.0-SNAPSHOT -c tta-demo
kubectl apply -f kubernetes/deployment.yaml
kubectl rollout status deployment/shop      # waits until the pod is ready
kubectl port-forward service/shop 8080:80   # keeps running
```

Then open http://localhost:8080. `k3d cluster delete tta-demo` removes the cluster again.

If the pod does not become ready, `kubectl describe pod -l app=shop` shows the failing probe, and `kubectl logs deployment/shop -c app-server` what Quarkus says.

Before you use it for real:

- **Images:** push both to your registry and change the two `image:` lines, with a version of your own. Deploy both from the same build.
- **Kafka:** set `KAFKA_BOOTSTRAP_SERVERS` to your broker.
- **Access from outside:** add an Ingress or a Gateway route to the Service. Leave `/q` out of it, or `/q/health` is public.
- **TLS at the Ingress:** set Quarkus's three proxy settings on the `app-server` container, which `kubernetes/deployment.yaml` shows as a comment, with the Ingress's address or the narrowest range that holds it (the comment says what a wide one allows). Otherwise the app takes every request for `http`, so its redirects and cookies are wrong, and sees the Ingress's address as the client's. The Ingress must set `X-Forwarded-Proto`, `X-Forwarded-Host` and `X-Forwarded-For` itself, not pass on the client's. This was tried with Traefik only.
- **The Render server:** keep its liveness probe. While it hangs, page loads get the static error page (`503`), then the pod gets no requests at all, and only that probe restarts it (after about 25 s when tried). When it crashes, Kubernetes restarts it within seconds; until then page loads get the error page, and JSON requests can fail for a moment too, since the pod is not ready. Its port 3000 is in no Service; leave it so.
- **Host names:** the app accepts every host name. To allow only your own, set `QUARKUS_HTTP_HOST_VALIDATION_ALLOWED_HOSTS` on the `app-server` container, with `localhost` in the list for the readiness probe: `shop.example,localhost`.
- **Replicas:** keep one while the app holds its data in memory; each pod would show its own. Several replicas were not tried with Hono behind.
- **Native image:** not tried with Hono behind either; `app-server/src/main/docker/Dockerfile.jvm` runs on the JVM.

## The tta Scaffolder

This project was generated by the tta Scaffolder; `.tta-scaffolder.properties` records its version and Choices. `./ttaw` runs exactly that version (it needs [JBang](https://www.jbang.dev)). [docs/tta.md](docs/tta.md) shows how to add a Technology or Technique, such as Kafka or validation, to this project after you have changed it.

## Architecture

Hexagonal architecture in the Triptych variant: one Maven module per direction and technology (`core`, `inbound-*`, `outbound-*`, `app-server`), plus Library modules `lib-<technology>` you add for code the Technology modules of one Technology share (only `cross` code, no Triptych role, no dependency on a Technology module; the problem details come from the `tta-http` library), packages cut into `feature.<x>` and `cross.<y>` (feature slices never use each other, a cross slice never uses a feature slice, and no slices form a cycle), roles `*Handler`, `*SPI`, `*Receiver`, `*Service`. `ArchitectureTest` in `app-server` enforces the rules the module graph cannot. External surrogates (`<root>.external`, stand-ins for other systems in dev and test) are no part of the system: every architecture test leaves them out of its scan.

- [Triptych concepts](https://github.com/svene/2026-12-06_tta/blob/main/docs/architecture/README.md)
- [Hexagonal → Triptych naming](https://github.com/svene/2026-12-06_tta/blob/main/docs/architecture/coming-from-hexagonal.md)
- [Virtual threads](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/virtual-threads/README.md): every blocking entry point (REST and Kafka Receivers) is `@RunOnVirtualThread`, nothing is `@Blocking`; `ArchitectureTest` checks both
- [Hono behind](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/hono-behind/README.md) and [Hono behind with Quarkus](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/hono-behind/quarkus.md): Quarkus answers every request. A Page URL and a `/uiroute/` component route answer `{route, vm}` envelopes as JSON; for a caller that asks for `text/html`, `HtmlRenderFilter` in `inbound-http-json-vm` sends the envelopes to the Render server `ui-hono` (Hono on Node), which makes HTML of them with the templates of `inbound-http-json-vm`. The Render server never calls Quarkus and gets no credentials, only the `lang` cookie and `Accept-Language`. When it does not answer, a page load gets a static error page (`503`), a form its problem details in English, and JSON answers go on. Quarkus also serves the assets `ui-hono` builds, under `/assets/<version>/`. The spec `inbound-http-json-vm.yaml` has the pages: each Page URL is a path that answers a page envelope, from a method of its feature's `*UiReceiver`. The Page table `app/pages.ts` adds their titles and order, and `UiPageUrls` is the list the filter reads (`PageUrlsTest` compares the three). The templates and the Actions are typed against the spec too (TypeScript types from openapi-typescript, Java Contracts from openapi-generator), so a mismatch breaks `mvn verify`. The Page table is also the menu, in its order: Restaurant (`/restaurant`), the default page, which `/` redirects to, Tables (`/tables`) and Kitchen (`/kitchen`). "Build and run" above says how to start both. `HonoBehindConventionsTest` in `app-server` checks what the compiler cannot
- [Server push](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/server-push/README.md): every page opens one channel, `GET /ui-events` (`UiEventsSSE` in `inbound-http-json-vm`), with `hx-sse` and the `hx-ui-events` extension. A push is a signal, a UI event with an optional id in its data (`event: OrderReceived`, `data: {"id":"4711"}`), never content; the extension fires it on `body`, and a component that shows the changed data lists it in `hx-trigger` (`X from:body`), together with `ChannelOpened from:body` (the catch-up after every opening of the channel) and `hx-sync="this:queue last"`. A request for a table shows the pending state: `ReservationAccepted` when it is stored, `ReservationConfirmed` with its id once it is decided; the waiting row also polls every 2 s, in case the signal is lost. A placed order (`OrderPlaced`) and guests leaving (`GuestsLeft`) are sent in `HX-Trigger` to the page that acted and pushed to every other page, so a second tab shows them too; the Kitchen page and the table's order list re-fetch on them. In development the same channel carries the dev reload: the UI event `DevReload` with the build id in its data, sent on connect and on each rebuild of the browser bundle (Quarkus, from `RenderServerDevReload`, also when `ui-hono` restarts after a change to a template or a message file); the page reloads when the id changes. Production never sends it. The audience is everyone. The server writes a comment line every 30 s (`ui-events.heartbeat`), below the shortest idle limit of an ingress (60 s at NGINX-based controllers). **Envoy Gateway** ends any response after its route's request timeout, 15 s by default, heartbeat or not: turn it off for the route (`HTTPRoute` `timeouts.request: 0s`, or `requestTimeout` in a `BackendTrafficPolicy`). `HonoBehindConventionsTest` fails the build when a component refetches on a UI event without `hx-sync="this:queue last"`
- [Kafka messaging](docs/kafka-messaging.md): the order slice's round trip through topic `orders`: `outbound-kafka` publishes, `inbound-kafka` consumes; when to send with an `Emitter` and when with a plain `KafkaProducer`
- Orders on the channel: With Kafka an order shows "sent" until the kitchen received it (`OrderReceived` with the order's id, pushed). **Limit:** the consumer group of `orders-in` delivers each message to one replica, so with several replicas only that replica's pages hear `OrderReceived`; the other replicas' pages catch up at the next re-fetch or `ChannelOpened`. See [Kafka messaging](docs/kafka-messaging.md)
- [Input validation](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/validation/README.md): "parse, don't validate"; `ValidationArchitectureTest` and `ValidationConventionsTest` in `app-server` keep inbound adapters on `parse(...)` and the domain values in one shape
- [OpenAPI, spec first](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/openapi/README.md): the hand-written spec `inbound-http-jsonapi/src/main/openapi/inbound-http-jsonapi.yaml` is the source of truth, served at `/openapi/inbound-http-jsonapi.yaml`, with Swagger UI at `/q/swagger-ui/` in dev mode. The build generates only the `*Contract` interfaces from it, with one generator execution per feature in the module's pom (shared configuration at plugin level; each execution names the feature's tags in `apisToGenerate` and its slice in `apiPackage`), so each Contract lands in its feature slice (`feature.reservation.ReservationContract`), next to the Receiver that implements it. A new feature with Contracts adds its tag to the spec and an execution to the pom of every module with Contracts for it; a forgotten execution or a misspelled tag fails the compile, since the Receiver cannot find its Contract. The Contract test checks the records against the schemas (`WireTypeStructureTest` in `inbound-http-jsonapi`) and every exchange of the `@QuarkusTest`s against the spec (`cross.contract` in `app-server`); a test that sends invalid input on purpose is marked `@InvalidInput`. [The json-vm spec](https://github.com/svene/2026-12-06_tta/blob/main/docs/technologies/http-json-vm/openapi.md) `inbound-http-json-vm/src/main/openapi/inbound-http-json-vm.yaml` does the same for the HTML UI, served at `/openapi/inbound-http-json-vm.yaml`: each `/uiroute/<Route>` path answers a `<Route>Envelope`, each Page URL a `<Page>UiPage`, each Action is a form post; the `*UiContract` and `*ActionContract` interfaces go into their feature slice, one execution per feature with both its tags (`ReservationUi,ReservationAction`), and `WireTypeStructureTest` in `inbound-http-json-vm` checks the Envelope records and `UiEventName`. `bin/openapi-breaking [base-ref]` reports breaking changes against `origin/main` with [oasdiff](https://github.com/oasdiff/oasdiff); `.github/workflows/openapi.yml` runs it on every pull request
- [Playwright end-to-end tests](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/e2e-testing/README.md): `e2e-playwright/` is its own npm project; `npm test` there builds and starts the app, then drives Chromium against it (`quarkus:dev` by default, since Kafka comes from Dev Services; `E2E_SERVER=jar` for the packaged app; `E2E_PORT` and `E2E_RENDER_PORT` for other ports); `PlaywrightConventionsTest` in `app-server` checks what running the suite cannot
