# TTA Scaffolder: Specification

A **Scaffolder**: a program that creates a new TTA (Triptych architecture) Quarkus project from a set of Choices, **without AI**. It replaces the skills repo's Setup guide (`/seswdevskills:setup-guide`) for new projects, with the same questions, the same output and the same commits. Its templates live in this repo, which is the only source of truth for them.

Vocabulary: [GLOSSARY.md](../GLOSSARY.md). Each section links the decision ticket that holds the detail and the reasoning; the map is [Spec a non-AI Scaffolder for TTA projects](https://github.com/svene/2026-11-29_tta-scaffolder/issues/1).

Out of scope: upgrading already-generated projects to a newer tta version (an open item) and Technology modules beyond Kafka. Adding Technologies and Techniques to an existing project is split between tta, which prints the reference patch (§9), and the skills, which apply it (§10).

## 1. Stack and distribution

([Which language](https://github.com/svene/2026-11-29_tta-scaffolder/issues/5), [How is the Scaffolder distributed and invoked?](https://github.com/svene/2026-11-29_tta-scaffolder/issues/6), [Templating head-to-head](https://github.com/svene/2026-11-29_tta-scaffolder/issues/2))

- **Language:** Java, compiled with `--release 25`, the Java version of the generated projects. There is one Java version, the current LTS; at the next LTS both move to it ([#33](https://github.com/svene/2026-11-29_tta-scaffolder/issues/33)). The jar's manifest says `Build-Jdk: 25`, from which JBang picks, or downloads, a Java that can run it.
- **Rendering:** JMustache (`com.samskivert:jmustache`), with HTML escaping **off** and strict missing variables **on**.
- **Templates:** spec-only Mustache: variables, sections, inverted sections and partials. No JMustache extras (`-first`, `-last`, `-index`, `this`, lambdas); a lint test enforces this.
- **Logic:** all logic lives in one function, `model(choices)`, which builds the render context: derived names, the package path, the layer list and the flags. The Scaffolder never patches its own output.
- **CLI:** picocli for flags, `--help`, `--version`, negatable booleans and the values of `--ui`. Prompts are plain lines on stdin; there is no TUI library.
- **Build:** Maven, the Maven wrapper and maven-shade-plugin produce one self-contained runnable jar, with templates as classpath resources.
- **Distribution:**
  - the jar is a GitHub Release asset;
  - `jbang-catalog.json` in this repo maps the alias `tta` to the latest release jar; the catalog repo `svene/jbang-catalog` maps its alias `tta` to `tta@svene/2026-11-29_tta-scaffolder`, so `jbang tta@svene` runs it, and `jbang app install tta@svene` installs the command `tta`;
  - there is no native image and no web UI;
  - semver tags `vX.Y.Z`; that one version is also the `scaffolder-version` recorded in generated projects.

## 2. Choices and the command

([How is the Scaffolder distributed and invoked?](https://github.com/svene/2026-11-29_tta-scaffolder/issues/6))

```
tta [<target-dir>] --group-id … --artifact-id … --package …
               --[no-]kafka --[no-]avro --ui <none|htmx-hono|hono-in-front|hono-behind|jablona>
               --[no-]validation --[no-]openapi --[no-]playwright
               [--choices <file>] [--verify] [--yes] [--non-interactive]
```

The Choices match the Setup guide:

- **Target directory:** the argument, else the current directory if it is empty. A non-empty target aborts before any question.
- **Artifact ID:** defaults to the target directory's name.
- **Group ID:** no default.
- **Package:**
  - suggested as `<groupId>.<artifactId with non-alphanumerics removed, lower-cased>`;
  - an answer starting with `<groupId>.` is the whole package; any other answer is appended to the group ID;
  - it must be dot-separated Java identifiers.
- **Java:** not a Choice. Generated projects use Java 25.
- **Virtual threads:** not a Choice. Every blocking entry point of a generated project is `@RunOnVirtualThread`, nothing is `@Blocking`; Kafka messages stay one at a time and in order per Receiver method (`max-concurrency=1`). The generated `ArchitectureTest` checks the annotations.
- **tta-libs:** not a Choice. A generated project takes its problem details (`ProblemDetail`, `ProblemResponse`, the `ProblemType` interface) from `io.github.svene:tta-http`, and with validation `@DomainValue`, `@TextForm`, `ConstructorValidation`, `FieldViolation` and `MessageCode` from `tta-validation`, at the version in the one property `tta-libs.version` of the parent pom. With validation, `tta-validation-processor` sits in `annotationProcessorPaths` of `core` and of `app-server` (for `quarkus:dev`, quarkus#10833) and generates each Domain value's `Parsed*` interface and constraint checks ([#75](https://github.com/svene/2026-11-29_tta-scaffolder/issues/75)). The project's Business-rule problems are an enum per HTTP module that implements `ProblemType`.
- **Message codes:** not a Choice, part of validation. Each violation in problem details carries `code` (the constraint's message key) and `params` next to its English `detail` and its `pointer`, and a form's View model carries `messages`: per field, the code and parameters of each validity state (`valueMissing`, `rangeUnderflow`, …), from the same constraints as its Field constraints. "must be a number" has a key of the project's own, `<package>.Number.message`, with its text in `core`'s `ValidationMessages.properties` and, with an HTML UI, its German one in `de.json`, so that a language stays one file ([#131](https://github.com/svene/2026-11-29_tta-scaffolder/issues/131)). A message written out in place has no code, as in every project without validation. `detail`, `title` and log lines stay English ([#76](https://github.com/svene/2026-11-29_tta-scaffolder/issues/76)). The HTML UIs show them in the User's language, see Message catalogs.
- **Message catalogs:** not a Choice, part of every HTML UI. This entry is about the three with Hono templates; for Jablona see its own entry. The messages are in `inbound-http-json-vm/src/main/messages/<tag>.json` (flat JSON, Message code to MessageFormat 2); the Scaffolder ships `en.json` and a complete `de.json`. `tta-i18n`, run by `exec-maven-plugin`, writes `message-codes.ts` from `en.json` before the `typecheck` execution, and with validation the messages of Hibernate Validator and of the project's `ValidationMessages*.properties` to `target/i18n` of the module that builds the catalogs (`inbound-http-json-vm` for htmx + Hono, `ui-hono` for Hono in front and Hono behind). `inbound-http-json-vm/catalogs.ts` merges them for every UI, one complete catalog per language: the project's JSON, then its properties, then Hibernate Validator, then English. Invalid MessageFormat 2, a parameter the English message lacks and an unknown code fail the build; gaps in a translation and codes no source names are warnings, since a build that fails on a gap gets the English text copied in. htmx + Hono has English and a manifest of the other catalogs in the virtual module `virtual:i18n`, Hono in front and Hono behind have `dist/i18n/<tag>.json` ([#83](https://github.com/svene/2026-11-29_tta-scaffolder/issues/83)). In htmx + Hono the User's language is the `lang` cookie's, else the first of the browser's with a catalog, else English; a switcher in the navbar sets the cookie and reloads. The bundle fetches the language's catalog as soon as it is parsed, the answers wait for it, and without it the page is in English. `index.html` holds no text: the bundle draws the frame and the error banner from the messages ([#84](https://github.com/svene/2026-11-29_tta-scaffolder/issues/84)). In Hono in front the Front server, and in Hono behind the Render server, translates per request, by the same rule with `Accept-Language` for the browser's languages. It reads the catalogs at startup and does not start without one; `t` throws outside a request. Pages are `Cache-Control: private`, and `Vary` names `Cookie` and `Accept-Language`. The browser bundle has no messages: the shell carries the four texts it shows, translated, as attributes of `#error-banner`. `infra/i18n.ts` imports nothing from hono, since `inbound-http-json-vm` and `ui-hono` each have their own copy and so their own `contextStorage`; the Front server hands it the request's language through `useCatalogs` ([#85](https://github.com/svene/2026-11-29_tta-scaffolder/issues/85)). Every text of the reservation and order templates is `t(code, params?)`, English only in `en.json`; plurals, choices and the numbers and times of a sentence are in the message (`.input … .match`, `:integer`, `:time precision=second`), a bare value takes `formatNumber`/`formatDate`, a status picks one code per status, written out. A Page title is a Message code without parameters (`PlainCode`): the `UiPage` constants hold it, with OpenAPI `app/pages.ts`, and `satisfies` checks it against `message-codes.ts`, so a misspelt one fails `tsc`; the Menu and the document title are `t(title)`, on the Front server per request. In Mustache, a MessageFormat 2 variant's quotes are `{{mf2Open}}…{{mf2Close}}`. `language.spec.ts` checks the German pages; no other language needs a spec. No generated page has a sentence with an element inside, so splitting one into codes is left to the tta docs ([#86](https://github.com/svene/2026-11-29_tta-scaffolder/issues/86)). Problem details are translated where the templates run, by `infra/problem-text.ts`: each violation with a `code` gets `text`, `translate(code, params, detail)`, and a problem of the application's own types gets `text` from its type, since a Business rule's Problem type (the full URI, `https://example.org/problems/table-not-occupied`) is its Message code, with the problem's members as parameters. An unknown code gives `detail` (or `title`); `about:blank` stays as it is. htmx + Hono adds `text` in the `hono` extension, after the catalog has loaded; Hono in front in the Front server's pass-through, which changes an `application/problem+json` answer by `text`, sent without a `Content-Length` like every answer it passes, and passes every other answer as it is; Hono behind in the Render server (`/problem-text`), which Quarkus asks for an htmx request's problem details and waits for 500 ms at most. With OpenAPI the spec does not describe `text`: the Front server adds it after the system has answered, and only the extension's TypeScript type has it. The form-problems extension has no catalog and only shows text, the same in every UI: `text`, else `detail`. With validation each form input carries the text of each validity state its View model names, `attrs(vm.constraints.x, vm.messages.x)` writing `data-validity-value-missing="…"` and so on (no attribute for a code without a message), and on `invalid` the extension makes it the field's custom validity, so the browser's message for a constraint is the server's word for word; an edit that leaves the field invalid sets the text of its new state at once, since Firefox keeps the message open and reads the text again ([#140](https://github.com/svene/2026-11-29_tta-scaffolder/issues/140)). A Problem type in `en.json` counts as used when a source quotes its last path segment. `language.spec.ts` checks a German violation, from the browser and from the server, with validation ([#87](https://github.com/svene/2026-11-29_tta-scaffolder/issues/87)).
- **Jablona:** the HTML UI with templates in Java ([Jablona](https://github.com/svene/jablona), `*.jablona`), rendered in Quarkus: one server, and no Node, neither at run time nor in the build (only the Playwright tests need it). The Receivers, Envelopes, Page table and Page URLs are those of Hono behind; `UiRouteSource` pairs a route's View model with its template (`UiComponent`), so a template of another View model does not compile, and `HtmlRenderFilter` renders in process. A mutation names the Java method, `actionUrl(OrderActionReceiver.class, "place", …)`, and `UiPage`, `UiRouteName` and `UiEventName` are used directly, so there is no typescript-generator. The Message catalogs are in `inbound-http-json-vm/src/main/resources/messages`; `JavaMessagesWriter` of tta-i18n checks them and writes `Msg.java`, one method per Message code with a type per parameter name, and `tta-i18n-runtime` translates per request. The browser gets plain JavaScript files, which render nothing and have no texts: htmx, its `hx-sse` extension and four of the project's own in `inbound-http-json-vm/src/main/resources/META-INF/resources/assets/js`, served as they are. `Assets` links each file with a hash of its content (`?v=…`) and lets the browser keep it for a year under that URL only; any other URL of an asset is `no-cache`. That gives up the type check and the minifying of these scripts, and they are a second version of the TypeScript the Hono UIs bundle, so a fix goes into both. A published library was the alternative; the scripts are few, and a project may want to change them ([#130](https://github.com/svene/2026-11-29_tta-scaffolder/issues/130)). What `javac` cannot see is in `JablonaConventionsTest`. In dev mode the open page reloads by itself: Quarkus looks for changes only on a request, so `QuarkusDevReload` (dev profile only) sends it one twice a second while a page is open; a restart closes the push channel, and the page that opens it again hears `DevReload` with the time of the start as its build id. So a changed template, message, script, stylesheet or Java class needs nothing else ([#116](https://github.com/svene/2026-11-29_tta-scaffolder/issues/116)). With OpenAPI ([#117](https://github.com/svene/2026-11-29_tta-scaffolder/issues/117)) the Receivers implement Contracts and answer the Envelope records of Hono behind. There is no route table: each Envelope names its template (`UiEnvelope.render()`), and `actionUrl` takes the Contract, `actionUrl(OrderActionContract.class, "place", …)`. `UiPage` (URLs, titles, order) and `UiRouteName` stay as enums in `cross`, as `UiEventName` does, since a template may load a component of another feature, whose Contract the slice rules forbid it to name. What `tsc` checks for Hono templates, Java tests do: `UiPageTest` (pages, `HX-Redirect` targets) and `UiRouteNameTest` (routes, and the `id` the templates give them) against the spec, `JablonaConventionsTest` for form fields against the Action's `@FormParam`s, with or without OpenAPI. The project builds as a native image, tried by hand with validation, with and without OpenAPI ([#118](https://github.com/svene/2026-11-29_tta-scaffolder/issues/118)); see Native image. ([#115](https://github.com/svene/2026-11-29_tta-scaffolder/issues/115)).
- **Native image:** not a Choice, and not built by the Scaffolder's checks. A generated project builds as a native image with `-Dquarkus.native.enabled=true` (it has no Maven profile `native`, so `-Dnative` alone does nothing), and its HTTP answers match the JVM build's: every record of an HTTP module (`inbound-http-*`) is `@RegisterForReflection`, since Quarkus REST registers a resource method's return type but not a `Response`'s entity ([#72](https://github.com/svene/2026-11-29_tta-scaffolder/issues/72)). The generated `ArchitectureTest` checks the annotation. With Jablona, the pages, fragments, problem details, languages and push channel of `jablona+validation` were compared with the JVM build once by hand and were the same ([#118](https://github.com/svene/2026-11-29_tta-scaffolder/issues/118)); With OpenAPI, `actionUrl` reads the `@Path`s of a generated Contract by reflection, and nothing registers those, so its Receiver has `@RegisterForReflection(targets = XActionContract.class)`, which `JablonaConventionsTest` checks; `actionUrl` throws if it does not find the method, instead of giving an empty URL. The pages, fragments, problem details and languages of `jablona+validation+openapi`, but not the push channel, were then compared the same way ([#139](https://github.com/svene/2026-11-29_tta-scaffolder/issues/139)). Kafka and Avro: Quarkus registers the type a channel sends or receives as JSON, but not the records nested in it, which a native image then cannot write; so every record of `inbound-kafka` and `outbound-kafka` is `@RegisterForReflection` too, which `KafkaConventionsTest` checks. Generated Avro classes need nothing: Quarkus registers each one. The topics of `kafka+avro+validation`, dead-letter topics and a registry outage included, were compared with the JVM build once by hand and were the same ([#77](https://github.com/svene/2026-11-29_tta-scaffolder/issues/77)); Kafka with an HTML UI was not tried natively.
- **Kubernetes:** not a Choice, part of Hono in front and Hono behind, which have two servers to deploy; htmx + Hono and Jablona have one, Quarkus, and get no example. It is a `Dockerfile` for each and an example `kubernetes/deployment.yaml`, one pod with two containers and a Service. Under Hono in front the Service leads to the Front server, under Hono behind to Quarkus, with the Render server in no Service. Both containers have a readiness probe and a `preStop` of 5 s; the Render server also has a liveness probe, since one that hangs would otherwise keep the pod out of the Service for good. The settings for an Ingress are a comment, because the trusted addresses depend on the cluster. The checks here do not deploy it: it is run by hand on k3d when it changes. Not tried with Hono behind, and the generated README says so where it matters: a native image, more than one replica, an Ingress controller other than Traefik; nor `@RolesAllowed` per page with OpenAPI ([#103](https://github.com/svene/2026-11-29_tta-scaffolder/issues/103)).
- **Technologies and Techniques** (terms of the [tta glossary](https://github.com/svene/2026-12-06_tta/blob/main/GLOSSARY.md): Kafka is a Technology, the others are Techniques): in chain order Kafka, Avro, the HTML UI, validation, OpenAPI, Playwright. The HTML UI is one Choice with five values, `--ui none`, `htmx-hono`, `hono-in-front`, `hono-behind` or `jablona`, so no two can be combined ([#122](https://github.com/svene/2026-11-29_tta-scaffolder/issues/122)); the others are yes/no. Playwright is only asked with an HTML UI; `--playwright` without an HTML UI is a usage error, since it cannot guess which. Avro (an Avro channel on Kafka in and out: inbound a supplier's Contract in an Avro schema and the supplier's External surrogate `external-inbound-kafka`; outbound this application's own Avro schema, auto-registered only in dev and test and checked offline for BACKWARD compatibility against the last released schema; both through Apicurio Registry) is asked right after a yes to Kafka; `--avro` turns Kafka on, `--avro` with `--no-kafka` is a usage error, and after `--no-kafka` alone Avro is simply off. OpenAPI goes with each HTML UI or none: with one it also makes the view-model routes spec first. Under Hono behind and Jablona that includes the Page URLs, whose `GET` answers a page envelope ([#101](https://github.com/svene/2026-11-29_tta-scaffolder/issues/101)).
- **Input validation:** group ID and artifact ID match `[A-Za-z0-9_.-]+` and are neither `.` nor `..`.

**Interactive or not:** prompts appear only when stdin is a TTY and `--non-interactive` is absent. Otherwise a Technology or Technique that is not named is off (`ui` is `none`), and the run prints which ones are; `tta diff --add` can add them later. A missing group ID or package is listed and the run exits 2, and so is the artifact ID when the target directory's name is not a valid one. Interactively, everything not given is asked. `--yes` skips the confirm screen; non-interactive runs skip it automatically.

## 3. Prompts, confirm screen, errors

([How do the interactive prompts and confirm screen read?](https://github.com/svene/2026-11-29_tta-scaffolder/issues/12), prototype branch `prototype/prompts`)

- **Question order:** artifact ID, group ID, package, then the Technologies and Techniques in chain order.
- **Wording:** one plain line per question in Setup guide wording, with the default in brackets. No hints and no step counter. Examples: `Artifact ID [shop]: `, `Kafka (inbound-kafka, outbound-kafka)? (y/n) `. The HTML UI is one numbered list, answered with the number or the name, with no default.
- **Given Choices:** Choices given by flags or `--choices` are neither asked nor echoed during the questions.
- **Invalid input:** one indented reason line, then the same question again, with no retry limit. End of input exits 2.
- **Confirm screen:**
  ```
  New project org.acme:shop, package org.acme.shop, Java 25, in /abs/dir
    1. Bare project           commit: Bare project shop (Quarkus 3.40.2.1, Java 25)
    2. Triptych               commit: Apply triptych architecture
    …                         (only the chosen steps)
  Each step gets its own commit. Nothing is built; add --verify to run ./mvnw verify at the end.
  Same run, non-interactive:
    tta /abs/dir --artifact-id shop --group-id org.acme --package org.acme.shop --kafka --no-avro --ui htmx-hono --no-validation --no-openapi --playwright
  Create this project? (y/n)
  ```
  With `--verify`, the second-to-last line reads `./mvnw verify runs once at the end.` Answering `n` prints `Nothing written.` and exits 1.
- **Errors:** on stderr as `tta: <what>` plus an indented hint line. Missing Choices are listed one flag per line (`--group-id <group-id>`), followed by an example command with the given Choices and placeholders for these. A flag or Choices file key from before `--ui` (`--hono-behind`, `hono-behind=true`) is an error that names the replacement (`use --ui hono-behind`, `Write ui=hono-behind instead.`).
- **Plain text only:** no ANSI colour or cursor control.

## 4. Generation, git and verify

([Git history and verify](https://github.com/svene/2026-11-29_tta-scaffolder/issues/7))

- **Prerequisites,** checked before anything is written: `git` on PATH and `user.name`/`user.email` resolvable. If either is missing, exit 1 with a hint. There is no `--no-git`.
- **One commit per step,** using the Setup guide's exact messages, for the chosen steps only:
  1. `Bare project <artifactId> (Quarkus <v>, Java 25)`
  2. `Apply triptych architecture`
  3. `Add Kafka (inbound-kafka, outbound-kafka)`
  4. `Add Avro (Apicurio Registry, external-inbound-kafka)`
  5. the HTML UI: `Add htmx + Hono frontend`, `Add Hono in front (ui-hono Front server)`, `Add Hono behind (ui-hono Render server)` or `Add Jablona (Java templates)`
  6. `Apply validation`
  7. `Apply OpenAPI`
  8. `Add Playwright browser tests`

  Bare and Triptych are always applied; the bare state exists only as the first commit. Each commit renders the cumulative prefix of the Choices into the same working tree: clear the tracked files, render, `git add -A`, commit. Every prefix is itself a valid state (see §7).
- **No build by default.** With `--verify`, `./mvnw verify` runs once on the final state. With Playwright chosen, `npm ci`, `npm run install:browsers` and `npm test` also run in `e2e-playwright`. A failure keeps the project and its commits, prints the failing command's output and exits 1.
- **Generation failure:**
  - finished commits stay;
  - the failed step's partial render stays uncommitted (`git reset --hard` undoes it);
  - the report names the step and the exception and prints a **reproduction line**: the Scaffolder version plus the full non-interactive flags command, with a note to delete the directory before rerunning;
  - exit 1.
- **Final report:** the absolute path, `git log --oneline`, the README's build commands, `cd e2e-playwright && npm test` when Playwright is chosen, and a note that Kafka's tests need Docker.

## 5. Templates

([How are the templates laid out in this repo?](https://github.com/svene/2026-11-29_tta-scaffolder/issues/9), [Kafka reference output](https://github.com/svene/2026-11-29_tta-scaffolder/issues/4))

- **Overlay layers:** `src/main/resources/templates/<layer>/`, one layer per step: `bare`, `triptych`, `kafka`, `avro`, `htmx-hono`, `hono-in-front`, `hono-behind`, `jablona`, `validation`, `openapi`, `playwright`. An HTML UI step first renders the directories it shares with other UIs, then its own (`Step.templateDirs()`):

    | Shared directory | Holds | Rendered by |
    |---|---|---|
    | `http-json-vm` | the Java of `inbound-http-json-vm`, its tests, pom and spec, the Message catalogs | every HTML UI |
    | `hono-templates` | the TypeScript of `inbound-http-json-vm`: templates, route tables (one per feature slice, joined in `routes.ts` outside the slices, [#129](https://github.com/svene/2026-11-29_tta-scaffolder/issues/129)), build, tests, the htmx extensions `form-problems.ts` and `hx-ui-events.ts`, `PageTableWriter` | `htmx-hono`, `hono-in-front`, `hono-behind` |
    | `vendored-assets` | htmx and Bulma | `hono-in-front`, `hono-behind`, `jablona` |
    | `ui-hono` | the rest of the Node module `ui-hono` that does not depend on where Hono runs, with the browser bundle's sources | `hono-in-front`, `hono-behind` |
    | `quarkus-pages` | what Quarkus needs to answer the Page URLs with HTML: `UiPageReceiver`, `UiPageResponse`, with OpenAPI the `*UiPage` page envelopes, and the error pages | `hono-behind`, `jablona` |

  - A state renders its layers in chain order, and a later layer's file replaces an earlier one at the same path.
  - Layers only add or replace, never delete. A file that a later step makes obsolete is wrapped in a negated section of that step's Choice instead (the `UiRouteName`, `UiPage` and Page table classes in `{{^openapi}}…{{/openapi}}`: with OpenAPI the spec `inbound-http-json-vm.yaml` takes their place; for Jablona, the `jablona` directory has smaller `UiRouteName` and `UiPage` enums in `{{#openapi}}…{{/openapi}}`).
- **Mirrored output tree:** a template's path is its output path, with Mustache tags in folder names (`core/src/main/java/{{pkgPath}}/…`). There is no mapping table. Where UIs keep the same file in different folders, the folder is a model key (`{{assetsDir}}`, `{{messagesDir}}`), so there is one source.
- **Shared files** (parent pom, app-server pom, `application.properties`, `README.md`, `.gitignore`) are whole templates in the layer that creates them, with sections such as `{{#kafka}}…{{/kafka}}`. There are no fragments and no anchors.
- **Render or copy:** only `*.mustache` files are rendered, with the suffix stripped. Everything else is copied byte-for-byte. Folder names are always rendered.
- **Conditional files:** a `*.mustache` file that renders to nothing produces no file and replaces nothing. A layer's file that only exists with another Technology or Technique is wrapped whole in that section (the `validation` layer's Kafka-only files in `{{#kafka}}…{{/kafka}}` and its Avro-only Delivery slice files in `{{#avro}}…{{/avro}}`, its HTML-UI-only files in `{{#httpJsonVm}}…{{/httpJsonVm}}`). Within one file, sections pick a variant: the `playwright` layer's `navigation.spec.ts` has the tests that hold for every UI whose HTML a server renders in `{{#serverHtml}}…{{/serverHtml}}`.
- **Dotfiles and permissions:** dotfiles use the `dot-` prefix (`dot-gitignore` → `.gitignore`), and the executable bit is preserved.
- **Path guard:** besides input validation (§2), every rendered path must normalise to inside the target directory; otherwise exit 1.
- **Kafka + validation:** in a Kafka + validation run, the Kafka commit is the kafka-only state, Kafka-only example consumer included, and the validation commit replaces it. This knowingly differs from the Setup guide's `adapter=none`.
- **Kafka-only consumer:** kept exactly as captured on branch `reference/kafka-only` (`ExampleMessageReceiver`, DLQ value serializer fix included).
- **Import:** the templates are copied once, by hand, from the skills repo's (`svene/2026-11-17_ai-skills`) `main` as it stands when implementation starts. `templates/SOURCE.md` records that commit hash and the skill → layer mapping.

## 6. Versions

([Where are dependency versions pinned and how are they bumped?](https://github.com/svene/2026-11-29_tta-scaffolder/issues/10), [Drift](https://github.com/svene/2026-11-29_tta-scaffolder/issues/13))

- **Literals in place:** each version stays a literal in the template that uses it: pom `<properties>`, `package.json` plus its lock file, `maven-wrapper.properties`, and vendored folder names (`…/js/htmx/4.0.2/htmx.js`, Bulma `1.0.4`).
- **No exceptions:** the SDKMAN JDK id is a literal in `dot-sdkmanrc.mustache`, and Quarkus (`3.40.1.2` at import) is a literal in the `bare` parent pom, with no override. `versions.env` is not carried over.
- **No version inventory file.**
- **No drift check:** after the import, nothing is synced with the skills repo. A later improvement there is ported only by deliberate choice, as an ordinary template change.
- **Bumps:** made by hand in this repo; no Renovate or Dependabot. The procedure, written down in the contributor docs:
  1. change the literal(s); for npm, regenerate the lock file with `npm install` in that template folder;
  2. `-Dgolden.update=true`;
  3. green PR (item 5 of §7);
  4. release.

## 7. Testing

([How is the Scaffolder tested?](https://github.com/svene/2026-11-29_tta-scaffolder/issues/8))

A **state** is one valid combination of Choices: the 72 combinations of Technologies and Techniques without Avro, plus the bare project. Avro adds `kafka+avro`, `kafka+avro+validation`, `kafka+avro+openapi` and `kafka+avro+validation+openapi`: it changes nothing in the UI and Playwright layers, so its combinations with them are not states, but its tests have test profiles, which OpenAPI's test class order has to keep apart.

1. **Unit tests (JUnit 5)** of `model(choices)` and the CLI. They cover:
   - package derivation;
   - the prefix sequence and commit messages;
   - layer selection;
   - flag validation;
   - missing-Choice exit 2, and what is off when not named;
   - `--choices` handling.

   Prompts run through an answer-source interface with a scripted implementation, and one test walks every prompt.
2. **Golden trees:** each state's full rendered tree for `org.acme:shop` is committed under `src/test/resources/golden/<state>/`, compared file by file and rewritten with `-Dgolden.update=true`.
3. **Git flow test:**
   - an all-yes run's `git log` shows the 7 messages in order, and each commit's tree equals its prefix state's golden tree;
   - an injected render error leaves the earlier commits, keeps the partial step uncommitted, exits 1 and prints the reproduction line.
4. **Template lint:** fails on JMustache extras in templates. A further unit test plants every case of item 5 in its state's rendered tree, so an edit that no longer fits fails without the matrix.
5. **Build matrix:**
   - each state is generated by the jar non-interactively and must pass its own `./mvnw verify`, plus `npm ci && npm run install:browsers && npm test` where Playwright is chosen;
   - the matrix is the 77 states, on JDK 25, less the states that a twin covers: a state is left out of CI if its `+playwright` twin exists and it has no folder in `verify-fails/`, since Playwright only adds files and the twin's job runs the same `./mvnw verify` first (`MatrixStatesTest` keeps this true). The golden trees of all 77 states stay;
   - the states with the most planted cases run in parts, `<state>.<N>of<M>`: a part generates the project, runs the clean steps, then the cases whose index in glob order is N-1 modulo M, so a new case lands in exactly one part;
   - planted violations, ported from the skill-tests, live in `src/test/resources/verify-fails/<state>/<case>/`: new files, copied to their paths in the state's clean project, and an `edits` file that changes files the project already has, plus an `expect` file of regexes, one per line (`#` starts a comment; a line `!<regex>` is one that must not match). After the state passes, each case runs the same steps; they must fail, every regex must match their output, and no `!` regex may. A `!` line lets a case show that something planted next to the violation is not reported (`kafka/external-surrogate-sends`: an External surrogate's Emitter is skipped, a feature class's is not);
   - an `edits` file holds blocks of `@@ <file>` followed by `-`, `+` and context lines, a diff without line numbers (format: CONTRIBUTING.md, "Planted cases"). The text to replace must be in the file exactly once; otherwise the case fails, naming the case and the file. A case never holds a full copy of a file that the clean project has.
6. **Where tests run:**
   - `./mvnw verify` in this repo runs items 1–4. It is fast, needs no Docker, and runs locally and on every push.
   - The build matrix runs on GitHub Actions, one job per state or part. A PR runs the PR set (29 states, 36 jobs): the states that have a folder in `verify-fails/`, and those that no other state has all options of and more. A release tag runs the full matrix (55 states, 62 jobs). `main` runs no matrix: its tree is the one the PR has tested. `MatrixStatesTest` keeps both job lists to these rules. Locally, run `./mvnw verify` plus one to three affected states. `bin/matrix <state>…` runs the named states, `bin/matrix` a default set (the states that have planted cases, plus each HTML UI with every option), and `bin/matrix --all` all 77 states, whole; `bin/matrix <state>.<N>of<M>` one part; `-j N` runs N states at a time; Kafka states are skipped locally without Docker.
   - A release tag is cut only from a commit whose PR was green. The tag's run is the first full one, and the jar is published only after all its matrix jobs are green.

## 8. Choices file

([What does the recorded answers file look like?](https://github.com/svene/2026-11-29_tta-scaffolder/issues/11))

- **What it is:** `.tta-scaffolder.properties` at the project root, rendered from the `bare` layer (`dot-tta-scaffolder.properties.mustache`) into every commit. Each commit's file describes exactly that commit's state.
- **Format:** a fixed key order, keys matching the flag names, no timestamp and no derived values:
  ```properties
  scaffolder-version=1.2.0
  group-id=org.acme
  artifact-id=shop
  package=org.acme.shop
  kafka=true
  avro=false
  ui=htmx-hono
  validation=false
  openapi=false
  playwright=false
  ```
- **Replay with `--choices <file>`:**
  - it loads every Choice from the file, and explicit flags override it: `--avro` over `kafka=false` turns Kafka on. What then contradicts itself is a usage error, e.g. `--ui none` over `playwright=true`;
  - an unknown key or invalid value exits 2 and names the key;
  - a missing key counts as a Choice not given (`tta diff` needs every key);
  - a file from before 2.0 has a key per HTML UI (`htmx-hono`, `hono-in-front`, `hono-behind`) instead of `ui`. It is not read: exit 2, with the `ui=` line to write instead. A project's `./ttaw` runs the version that wrote its file, so it is not affected;
  - the key `java`, which tta wrote up to 0.18.0, is no Choice any more: `java=25` is ignored, and `java=21` exits 2, before the check of the old UI keys, with the hint that 0.18.0 is the last version that supports Java 21. `tta diff` does the same;
  - a different `scaffolder-version` only warns;
  - the target directory still comes from the argument or the current directory.
- **The reproduction line** stays a flags command.

## 9. CLI contract

([What does the Scaffolder's CLI promise its callers?](https://github.com/svene/2026-11-29_tta-scaffolder/issues/14))

The callers are people, scripts, CI and the skills (§10). Skills call only `./ttaw diff`.

- **`./ttaw`:** a POSIX shell script generated into every project (`bare` layer, executable). It runs the tta version recorded as `scaffolder-version` in `.tta-scaffolder.properties`, through JBang, from that version's GitHub release jar, e.g. `./ttaw diff --add kafka`. It exits 2 when the file, the version or JBang is missing. No Windows script for now. `docs/tta.md` (`bare` layer, static text) tells the project's users how to add a Technology or Technique with `./ttaw diff` and `git apply`, with and without conflicts; it is written for the tta version that generated the project.
- **`tta diff --add <technique>[,…] [--choices <file>] [--target <dir>]`:** prints the patch that adds Technologies or Techniques to an existing project. It never touches the project.
  - `<technique>`: `kafka`, `avro` (needs `kafka`, present or added in the same call), `htmx-hono`, `hono-in-front`, `hono-behind`, `jablona`, `validation`, `openapi`, `playwright`; `htmx-hono`, `hono-in-front`, `hono-behind` and `jablona` exclude each other; `playwright` needs one of these four, present or added in the same call.
  - `--choices` defaults to `./.tta-scaffolder.properties`.
  - stdout is a git-format unified diff (`a/` and `b/` prefixes, paths relative to the project root, binary hunks, no renames) from the render of the file's Choices to the render of those Choices plus the added ones. It includes the `.tta-scaffolder.properties` change.
  - `--target <dir>` (new or empty) also writes the target render there, for copying files verbatim.
  - A different `scaffolder-version` only warns on stderr.
  - Exit 2: unknown or already-present Technology or Technique, `avro` without `kafka`, two HTML UIs, `playwright` without an HTML UI, missing or incomplete Choices file, non-empty `--target`.
- **Exit codes:** 0 success; 1 any other failure (`n` at the confirm screen, git prerequisites, render error, path guard, `--verify` failure); 2 a usage error or a missing Choice.
- **Stable:** flag names and meanings, exit code meanings, the Choices file's keys, the commit messages, `./ttaw`'s behaviour and the `tta diff` interface above (arguments, output format, exit codes). The skills build on the last two.
- **Not stable:** human-readable text (prompt wording, screen layout, report and error wording). There is no machine-readable output.
- **Semver:**
  - **major:** a flag removed or renamed, an exit code's meaning changed, a Choices file key changed, or an incompatible change to `./ttaw` or `tta diff`;
  - **minor:** a new flag, a new Technology or Technique, or other changes to generated code;
  - **patch:** a release with only version bumps.
- **Not provided:** `--dry-run` and a `--templates` override. `./ttaw` is the version pin; there is no pinned JBang catalog alias.
- **`tta diff` and a target directory named `diff`:** `tta diff` always means the subcommand. To generate into a directory called `diff`, pass `./diff`.

## 10. The skills

The skills repo (`svene/2026-11-17_ai-skills`, plugin `tta` in the `svenemarket` marketplace) adds Technologies and Techniques to existing tta projects and runs conformance checks. tta is the only source of their code.

| | tta | Skills |
|---|---|---|
| Creating a project | the only way | nothing |
| Technology and Technique code | the only source (templates) | none: it comes from `./ttaw diff` |
| Adding a Technology or Technique to an existing project | prints the reference patch | applies it with judgment (renamed or deleted files, user rules to move, behaviour changes to report) |
| Rules that tests can check | generated tests, plus §7's planted violations | run `./mvnw verify` |
| Rules that need judgment | – | conformance checks |

- **A technology comes to tta first,** as a flag with templates; only then does it get a skill.
- **Supported projects:** generated by tta ≥ 0.6.0, i.e. with `./ttaw` and `.tta-scaffolder.properties`. Projects not made by tta are not supported.
- **Open, out of scope:** upgrading a project to a newer tta version.
