# Template source

Imported once, by hand, from the skills repo `svene/2026-11-17_ai-skills` at `main` commit
`ccc6ad2`. Nothing is synced afterwards; see `docs/SPEC.md` §5 and §6.

| Layer        | Skill                                                       | Commit message                     |
|--------------|-------------------------------------------------------------|------------------------------------|
| `bare`       | `bare-project`                                              | `Bare project <a> (Quarkus <v>, Java <j>)` |
| `triptych`   | `triptych`                                                  | `Apply triptych architecture`      |
| `kafka`      | `reference/kafka-only` branch of this repo (`c8ee9a5`)      | `Add Kafka (inbound-kafka)`        |
| `avro`       | written by hand from the tta prototype `prototypes/avro-channel` (inbound) and from the issue #24 decision (outbound, which the prototype lacks) | `Add Avro (Apicurio Registry, external-inbound-kafka)` |
| `htmx-hono`  | `htmx-hono`                                                 | `Add htmx + Hono frontend`         |
| `hono-in-front` | written by hand from the tta prototype, for `svene/2026-12-06_tta` issue #6 (ADR 0006) | `Add Hono in front (ui-hono Front server)` |
| `hono-behind` | from the tta prototype `prototype/hono-behind`, for `svene/2026-12-06_tta` issue #88 (ADR 0012) | `Add Hono behind (ui-hono Render server)` |
| `jablona` | from the tta prototype `prototypes/jablona` (`changes.patch`), for this repo's issue #109; what it shares with Hono behind comes from tta 1.16.1 | `Add Jablona (Java templates)` |
| `validation` | `validation` (with `add-infrastructure.sh`)                 | `Apply validation`                 |
| `openapi`    | written by hand from a prototype, for `svene/2026-12-06_tta` issue #4 (ADR 0004) | `Apply OpenAPI` |
| `playwright` | `playwright`                                                | `Add Playwright browser tests`     |

The layer files were derived from the skills' script output for each state, with the project
names replaced by `{{groupId}}`, `{{artifactId}}`, `{{package}}` and `{{pkgPath}}`. The shared
files (`pom.xml`, `app-server/pom.xml`, `core/pom.xml`, `README.md`, `.gitignore`,
`application.properties`) were written by hand with sections.

A `.mustache` file whose render is empty produces no file. The validation layer uses this for
files that exist only with Kafka (`{{#kafka}}…{{/kafka}}`) or the `inbound-http-json-vm` module
(`{{#httpJsonVm}}…{{/httpJsonVm}}`) chosen. The delivery slice's `Delivery`, `ParsedDelivery` and
`DeliveryNotificationReceiver` in the validation layer exist only with Avro (`{{#avro}}…{{/avro}}`) and
replace the avro layer's plain versions.

Some template directories are not steps but shared by HTML UIs. `Step.templateDirs()` lists what a step renders, the
shared directories first and the UI's own last:

| Directory | Holds | `htmx-hono` | `hono-in-front` | `hono-behind` | `jablona` |
|---|---|---|---|---|---|
| `http-json-vm` | the Java side of the `inbound-http-json-vm` module (View models, Envelopes, Receivers, routes and pages), its tests, pom and spec; the Message catalogs | x | x | x | x |
| `hono-templates` | the TypeScript side of that module: the Hono templates and their helpers, `api.ts`, a route table per feature slice (`*-routes.ts`) and `routes.ts`, which joins them outside the slices, `pages.ts`, `spec.ts`, `catalogs.ts`, `package.json` and its lock file, `tsconfig.json`, `test/`; the htmx extensions `form-problems.ts` and `hx-ui-events.ts`; and `PageTableWriter`, which writes TypeScript | x | x | x | |
| `vendored-assets` | htmx and Bulma, for a UI whose HTML is rendered on a server | | x | x | x |
| `ui-hono` | the rest of the Node module `ui-hono` without its server: shell, build, `infra/i18n.ts`, the Dockerfiles, the conventions test, and the browser bundle's sources (`browser/`), two of which re-export the htmx extensions from `inbound-http-json-vm` | | x | x | |
| `quarkus-pages` | what Quarkus needs to answer the Page URLs with HTML: `UiPageReceiver`, `UiPageResponse`, `error-4xx.html`, `error-5xx.html` | | | x | x |

`http-json-vm` and `hono-templates` came from the `htmx-hono` skill like the rest of that layer.

Two folders are model keys, since UIs may keep the same files in different places: `{{assetsDir}}` (in
`vendored-assets`) and `{{messagesDir}}` (in `http-json-vm`). Jablona has values of its own:
`inbound-http-json-vm/src/main/resources/META-INF/resources/assets` and `inbound-http-json-vm/src/main/resources/messages`.

Jablona's scripts (`error-rules.js`, `form-problems.js`, `hx-ui-events.js`, `language-switcher.js` in `jablona`) are plain
JavaScript versions of the TypeScript files of the same names in `ui-hono` and `hono-templates`: that UI has no Node to
build them with. Change both.

Files that only one UI needs
are gated with `{{#htmxHono}}`, `{{#honoInFront}}`, `{{#honoBehind}}` or `{{#jablona}}`, files that both UIs with `ui-hono`
need with `{{#uiHono}}`, and what the three UIs with Hono templates share, but not Jablona, with `{{#honoTemplates}}`.
`{{#serverHtml}}` is every UI whose HTML a server renders (all but htmx + Hono), `{{#quarkusPages}}` Hono behind and Jablona,
`{{#oneServer}}` htmx + Hono and Jablona. `{{#httpJsonVm}}` and `{{^honoBehind}}` hold for Jablona too. Never `{{^honoInFront}}` for htmx + Hono: it holds for Hono behind too. `infra/i18n.ts` has the same exports for the
templates in every UI, but two versions: one in `htmx-hono`, one in `ui-hono`.

`{{honoServer}}` is what the texts of `ui-hono` call the server, "Front server" or "Render server",
and `{{honoConventionsTest}}` the conventions test's class and file name. `hono-in-front` and
`hono-behind` hold what depends on where Hono runs: `server.ts`, `main.ts`, `dev.ts` and `server.test.ts`; Hono in
front also its `kubernetes/deployment.yaml`, Hono behind its own one, `HtmlRenderFilter` and the Render server's client in
`inbound-http-json-vm`, `HtmlRenderTest` and the dev reload (`cross.devreload`).

With OpenAPI and an HTML UI (`svene/2026-12-06_tta` issue #4 item 5, written by hand from the tta
prototypes), the spec `inbound-http-json-vm.yaml` replaces the Java route and page enums and the
typescript-generator output. Since the `openapi` step comes after the UI steps, and a layer
cannot delete, the files an OpenAPI run does not have (`UiRouteName`, `UiRouteReceiver`,
`UiRouteSource`, `UiRouteCatalog`, `UiResponse`, `UiRoute`, `UiPage`, `PageTableWriter`,
`PageTableCheck`, `UiPageCatalog`, `UiPageDefinition`, `PageRoute`, `api.ts`, `api-client.ts`,
`route-helpers.ts` and their unit tests) are wrapped whole in `{{^openapi}}…{{/openapi}}` in the
`http-json-vm` and `hono-templates` directories, and the files that change carry
`{{^openapi}}`/`{{#openapi}}` sections where they differ. The new files (`spec.ts`, the
Envelope records, `app/pages.ts`, the spec, `WireTypeStructureTest`) are wrapped whole in
`{{#openapi}}`; `app/pages.ts` exists without OpenAPI too, for htmx-hono only, where it checks the
generated Page table and gives it to the browser (`infra/page-table.ts`). Files that used to be copied (`package-lock.json`, `route-helpers.ts`,
`api-client.ts`, the reservation templates, `hx-hono.ts`, `ui-hono`'s `error-rules.ts`,
`pages.ts` and `server.ts`, htmx-hono's `main.ts`) became `.mustache` files for that. `inbound-http-json-vm`'s
`package-lock.json.mustache` holds two whole lock files, one per value of `openapi`.
Hono behind has the Page URLs in the spec (`svene/2026-11-29_tta-scaffolder` issue #101, from the prototype's
`openapi/changes.patch`): `PageUrls`, `UiPageUrls` and `PageUrlsTest` are
wrapped in `{{#openapi}}` in the `hono-behind` directory, the `*UiPage` records and `PageEnvelopeTest` in `quarkus-pages`, `UiPageReceiver` and `UiPageResponse` in `quarkus-pages` in `{{^openapi}}`. The
prototype's `/overview` page is not generated: it would exist with OpenAPI only.
Jablona with OpenAPI (this repo's issue #117) was written by hand; no prototype has it. Its `UiPage`, `UiRouteName`,
`UiPageDefinition`, `UiPageCatalog`, `UiEnvelope`, `UiPageEnvelope`, `UiPageTest` and `UiRouteNameTest` are wrapped in
`{{#openapi}}` in the `jablona` directory, the first four over the ones of `http-json-vm`, which are in `{{^openapi}}`.
