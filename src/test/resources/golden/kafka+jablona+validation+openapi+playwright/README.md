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
./mvnw compile quarkus:dev -pl app-server -am    # compile: Maven generates the texts and the templates' classes
```

Open http://localhost:8080. After a change the open page reloads by itself, within a few seconds:

| Changed | What happens |
|---|---|
| a template (`*.jablona`), a message in `messages/<tag>.json`, a script or stylesheet in `META-INF/resources/assets/`, a Java class of any module | Quarkus restarts and the page reloads |
| a new template, a new Message code or language | restart dev mode |

While a template or class does not compile, the page stays as it is, the log repeats the error, and the page reloads once
it compiles again. When the application fails to start, reload the page by hand after the fix.

After adding a **new** class to a module other than `app-server` (for example a Handler or a record in `core`), restart
dev mode. Since Quarkus 3.34 the live reload does not see such a class: if anything loads it at startup, the reload
fails with `ClassNotFoundException` and every request answers 500 until the restart. Changes to existing classes, and
new classes in `app-server`, reload fine.

Run the packaged app:

```sh
java -jar app-server/target/quarkus-app/quarkus-run.jar
```

Then open http://localhost:8080. `curl localhost:8080/tables` shows the JSON envelope of a page, and
`curl -H 'Accept: text/html' localhost:8080/tables` its HTML.

Or build a native image, here in a container, so that only Docker is needed, and run it:

```sh
./mvnw package -DskipTests -Dquarkus.native.enabled=true -Dquarkus.native.container-build=true
./app-server/target/app-server-1.0.0-SNAPSHOT-runner
```

This is not part of the build's checks. It was tried by hand, with validation, with and without OpenAPI, and
answered like the JVM build; Kafka was not tried in a native image.

## Messages and languages

The texts of the user interface are in `inbound-http-json-vm/src/main/resources/messages/<tag>.json`, one flat file per language, named by its BCP 47 tag (`de.json`, `pt-BR.json`): Message code to message in [MessageFormat 2](https://messageformat.unicode.org). English is always offered; `en.json` defines the codes. Codes are `<slice>.<component>.<element>`, with `common.` for text several slices share and `app.` for the frame. `de.json` is the worked example of a further language: adding one is one JSON file, a copy of `de.json` translated; delete `de.json` to remove German. A project that deletes `de.json` deletes `e2e-playwright/tests/language.spec.ts` too, or changes it to a language of its own; no further language needs a spec.

Every text of the pages is a Message code, never an English default in a template. The build generates `Msg.java` with one method per code of `en.json` and a type for each parameter name, so a missing or swapped one does not compile: `${Msg.orderKitchenLine(Msg.item(line.item()), Msg.quantity(line.quantity()))}`. Plurals and choices are in the message, `.input {$persons :integer} .match $persons one {{{$persons} person}} * {{{$persons} persons}}`, and so are the numbers and times of a sentence (`{$since :time precision=second}`); a bare value takes `Texts.formatNumber` or `Texts.formatDate`. A status picks one code per status. A page's title is a method of `Msg` too, in the constants of `UiPage`. A message is plain text, never HTML.

The User's language is the one of the `lang` cookie, else the first of the browser's languages (`Accept-Language`) that has a Message catalog, else English. The switcher in the navbar sets the cookie for a year and loads the page again; input not yet sent is lost. Numbers and dates take the region of the browser's language: with `de-CH` the texts come from `de.json` and the numbers are Swiss. Pages are answered with `Cache-Control: private`, and `Vary` names the cookie and `Accept-Language`. The few texts the browser bundle shows itself come with the page, as attributes of `#error-banner`. Problem details keep their English `detail`; for htmx each gets a `text` in the User's language.

The methods of `Msg` and the formats of `Texts` work only inside `Texts.in(language, ...)`, which `HtmlRenderFilter` calls per request; elsewhere they throw. A unit test of a template does the same: `Texts.in(Msg.LANGUAGES.choose("en", null), () -> KitchenOrders.render(vm))`.

A message comes from the language's file, else from the project's `ValidationMessages*.properties`, else from Hibernate Validator, else it is the English one. The project's own constraint messages, such as `org.acme.shop.Number.message`, have their English text in `core`'s `ValidationMessages.properties` and their translations in the language's file. A region adds to its language: `pt-BR.json` needs only what differs from `pt.json`.

- The build (`JavaMessagesWriter` of tta-i18n) **fails** on a message that is not valid MessageFormat 2 or uses a function or option the application does not have, on a parameter the English message does not have, and on a code in a translation that does not exist in English or in the validation messages.
- It **warns** of codes a translation lacks, which are shown in English, and of codes in `en.json` that no source names. The latter is fine for a code put together at runtime.

Dev mode shows a changed message, and the open page reloads (`quarkus.live-reload.watched-resources`, where a new language is added too). A new or renamed code in `en.json`, a new language and a changed `ValidationMessages*.properties` need a restart of dev mode with `compile`, since Maven generates from them.

## The tta Scaffolder

This project was generated by the tta Scaffolder; `.tta-scaffolder.properties` records its version and Choices. `./ttaw` runs exactly that version (it needs [JBang](https://www.jbang.dev)). [docs/tta.md](docs/tta.md) shows how to add a Technology or Technique, such as Kafka or validation, to this project after you have changed it.

## Architecture

Hexagonal architecture in the Triptych variant: one Maven module per direction and technology (`core`, `inbound-*`, `outbound-*`, `app-server`), plus Library modules `lib-<technology>` you add for code the Technology modules of one Technology share (only `cross` code, no Triptych role, no dependency on a Technology module; the problem details come from the `tta-http` library), packages cut into `feature.<x>` and `cross.<y>` (feature slices never use each other, a cross slice never uses a feature slice, and no slices form a cycle), roles `*Handler`, `*SPI`, `*Receiver`, `*Service`. `ArchitectureTest` in `app-server` enforces the rules the module graph cannot. External surrogates (`<root>.external`, stand-ins for other systems in dev and test) are no part of the system: every architecture test leaves them out of its scan.

- [Triptych concepts](https://github.com/svene/2026-12-06_tta/blob/main/docs/architecture/README.md)
- [Hexagonal → Triptych naming](https://github.com/svene/2026-12-06_tta/blob/main/docs/architecture/coming-from-hexagonal.md)
- [Virtual threads](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/virtual-threads/README.md): every blocking entry point (REST and Kafka Receivers) is `@RunOnVirtualThread`, nothing is `@Blocking`; `ArchitectureTest` checks both
- [Jablona](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/jablona/README.md) and [Jablona with Quarkus](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/jablona/quarkus.md), HTML templates in Java ([`io.github.svene:jablona`](https://github.com/svene/jablona)): Quarkus answers every request. A Page URL and a `/uiroute/` component route answer `{route, vm}` envelopes as JSON; for a caller that asks for `text/html`, `HtmlRenderFilter` in `inbound-http-json-vm` makes HTML of them, in the same process, with the `.jablona` templates next to the Receivers. Each `*Envelope` record names its route's template (`UiEnvelope`), so a mismatch does not compile. A template that fails gives a page load a static error page and htmx problem details, both `500`. Quarkus also serves htmx, Bulma and the project's own scripts, plain JavaScript files in `META-INF/resources/assets/` of `inbound-http-json-vm`, without a build step: the project needs no Node, except for the browser tests. A page links each file with a hash of its content (`Assets`), so the browser may keep it for a year. The spec `inbound-http-json-vm.yaml` has the pages, routes and Actions: each Page URL is a path that answers a page envelope, from a method of its feature's `*UiReceiver`. Templates take an Action's URL from its Contract (`actionUrl`) and a route's from the enum `UiRouteName`; `UiRouteNameTest` and `UiPageTest` compare the enums with the spec. The Java `UiPage` enum is the Page table, which adds the titles and the order, and also the menu, in its order: Restaurant (`/restaurant`), the default page, which `/` redirects to, Tables (`/tables`) and Kitchen (`/kitchen`). `JablonaConventionsTest` in `app-server` checks what the compiler cannot
- [Server push](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/server-push/README.md): every page opens one channel, `GET /ui-events` (`UiEventsSSE` in `inbound-http-json-vm`), with `hx-sse` and the `hx-ui-events` extension. A push is a signal, a UI event with an optional id in its data (`event: OrderReceived`, `data: {"id":"4711"}`), never content; the extension fires it on `body`, and a component that shows the changed data lists it in `hx-trigger` (`X from:body`), together with `ChannelOpened from:body` (the catch-up after every opening of the channel) and `hx-sync="this:queue last"`. A request for a table shows the pending state: `ReservationAccepted` when it is stored, `ReservationConfirmed` with its id once it is decided; the waiting row also polls every 2 s, in case the signal is lost. A placed order (`OrderPlaced`) and guests leaving (`GuestsLeft`) are sent in `HX-Trigger` to the page that acted and pushed to every other page, so a second tab shows them too; the Kitchen page and the table's order list re-fetch on them. In development the same channel carries the dev reload: Quarkus looks for changes only when a request comes in, so `QuarkusDevReload` sends it one twice a second while a page is open. A restart closes the channel; the page opens it again and hears the UI event `DevReload` with the build id, the time of the start, in its data, and reloads when the id changes. Production never sends it. The audience is everyone. The server writes a comment line every 30 s (`ui-events.heartbeat`), below the shortest idle limit of an ingress (60 s at NGINX-based controllers). **Envoy Gateway** ends any response after its route's request timeout, 15 s by default, heartbeat or not: turn it off for the route (`HTTPRoute` `timeouts.request: 0s`, or `requestTimeout` in a `BackendTrafficPolicy`). `JablonaConventionsTest` fails the build when a component refetches on a UI event without `hx-sync="this:queue last"`
- [Kafka messaging](docs/kafka-messaging.md): the order slice's round trip through topic `orders`: `outbound-kafka` publishes, `inbound-kafka` consumes; when to send with an `Emitter` and when with a plain `KafkaProducer`
- Orders on the channel: With Kafka an order shows "sent" until the kitchen received it (`OrderReceived` with the order's id, pushed). **Limit:** the consumer group of `orders-in` delivers each message to one replica, so with several replicas only that replica's pages hear `OrderReceived`; the other replicas' pages catch up at the next re-fetch or `ChannelOpened`. See [Kafka messaging](docs/kafka-messaging.md)
- [Input validation](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/validation/README.md): "parse, don't validate"; `ValidationArchitectureTest` and `ValidationConventionsTest` in `app-server` keep inbound adapters on `parse(...)` and the domain values in one shape
- [OpenAPI, spec first](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/openapi/README.md): the hand-written spec `inbound-http-jsonapi/src/main/openapi/inbound-http-jsonapi.yaml` is the source of truth, served at `/openapi/inbound-http-jsonapi.yaml`, with Swagger UI at `/q/swagger-ui/` in dev mode. The build generates only the `*Contract` interfaces from it, with one generator execution per feature in the module's pom (shared configuration at plugin level; each execution names the feature's tags in `apisToGenerate` and its slice in `apiPackage`), so each Contract lands in its feature slice (`feature.reservation.ReservationContract`), next to the Receiver that implements it. A new feature with Contracts adds its tag to the spec and an execution to the pom of every module with Contracts for it; a forgotten execution or a misspelled tag fails the compile, since the Receiver cannot find its Contract. The Contract test checks the records against the schemas (`WireTypeStructureTest` in `inbound-http-jsonapi`) and every exchange of the `@QuarkusTest`s against the spec (`cross.contract` in `app-server`); a test that sends invalid input on purpose is marked `@InvalidInput`. [The json-vm spec](https://github.com/svene/2026-12-06_tta/blob/main/docs/technologies/http-json-vm/openapi.md) `inbound-http-json-vm/src/main/openapi/inbound-http-json-vm.yaml` does the same for the HTML UI, served at `/openapi/inbound-http-json-vm.yaml`: each `/uiroute/<Route>` path answers a `<Route>Envelope`, each Page URL a `<Page>UiPage`, each Action is a form post; the `*UiContract` and `*ActionContract` interfaces go into their feature slice, one execution per feature with both its tags (`ReservationUi,ReservationAction`), and `WireTypeStructureTest` in `inbound-http-json-vm` checks the Envelope records and `UiEventName`. `bin/openapi-breaking [base-ref]` reports breaking changes against `origin/main` with [oasdiff](https://github.com/oasdiff/oasdiff); `.github/workflows/openapi.yml` runs it on every pull request
- [Playwright end-to-end tests](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/e2e-testing/README.md): `e2e-playwright/` is its own npm project; `npm test` there builds and starts the app, then drives Chromium against it (`quarkus:dev` by default, since Kafka comes from Dev Services; `E2E_SERVER=jar` for the packaged app; `E2E_PORT` for other ports); `PlaywrightConventionsTest` in `app-server` checks what running the suite cannot
