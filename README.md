# TTA Scaffolder

A command-line tool that creates a new Quarkus multi-module project in the Triptych architecture (TTA), without AI. It uses Java 25. You choose which Technologies and Techniques you want: Kafka consumers, an HTML UI with htmx and templates in TypeScript (Hono) or Java (Jablona), "parse, don't validate" input validation, OpenAPI spec first and Playwright browser tests. You get a project whose `./mvnw verify` is green, with one git commit per step. Terms are defined in [GLOSSARY.md](GLOSSARY.md).

## Usage

### Run it

With [JBang](https://www.jbang.dev/), once a release is published:

```sh
jbang tta@svene shop              # run it once
jbang app install tta@svene       # or install a `tta` command on your PATH
tta shop
```

To update to a new release, make JBang fetch the jar again; the installed `tta` command stays as it is:

```sh
jbang --fresh tta@svene --version # prints the new version
tta --version                     # the installed command now uses it too
```

If it still prints the old version, clear JBang's cache with `jbang cache clear` and run `tta --version` again.

Or build it from source (needs Java 25 or newer) and define the command yourself:

```sh
./mvnw package
alias tta="java -jar $PWD/target/tta-scaffolder.jar"
tta shop
```

The examples below use `tta`.

Prerequisites for the Scaffolder:
- Java 25 or newer. JBang downloads it if you have none.
- git, with `user.name` and `user.email` set.

Prerequisites for the generated project:
- Java 25.
- tta-libs 0.8.0 in the local Maven repository, until it is on Maven Central ([planned for January 2027](https://github.com/svene/2026-12-18_tta-libs/issues/13)): clone [tta-libs](https://github.com/svene/2026-12-18_tta-libs) at `v0.8.0` and run `mvn install -DskipTests` there.
- For `--ui jablona`: Jablona 0.2.0-SNAPSHOT in the local Maven repository, until 0.2.0 is on Maven Central: clone [Jablona](https://github.com/svene/jablona), check out `7502f8b1` and run `mvn install -DskipTests -am -pl jablona-translator,jablona-maven-plugin,jablona-quarkus/deployment` there.
- Docker, when it uses Kafka; the tests use a Dev Services broker.
- A system Node with `npm`, for Playwright only.

### Interactive

`tta shop` creates the project in `./shop`, which must be new or empty. On a terminal it asks for:
- group ID and artifact ID;
- Java package, suggested from the two IDs; a name without the group ID prefix is appended to the group ID;
- the HTML UI, from a numbered list: none, htmx + Hono, Hono in front, Hono behind or Jablona (HTML templates in Java, rendered by Quarkus);
- yes or no for Kafka, Avro, validation, OpenAPI and Playwright. Avro (an Avro channel on Kafka in and out with Apicurio Registry: a supplier's schema in, this application's own schema out) is asked only after a yes to Kafka, and Playwright only with an HTML UI.

It then shows the plan and the equivalent non-interactive command, and writes nothing until you answer `y`. The chain, with one commit per step:

```text
bare project → triptych → Kafka → Avro → HTML UI → validation → OpenAPI → Playwright
               (always)   (each optional, in this order; Avro needs Kafka, Playwright needs an HTML UI)
```

At the end it prints the commits and the commands to build and run the project.

### Non-interactive

Name what you want; when stdin is not a terminal, or with `--non-interactive`, nothing is asked. A Technology or Technique you do not name is off, and the run prints which ones are; you can [add one later](#adding-a-technology-or-technique-to-an-existing-project). Group ID and package are required:

```sh
tta shop --non-interactive --group-id org.acme --package org.acme.shop \
  --kafka --ui htmx-hono --validation --playwright --verify
```

| Flag | Meaning |
|------|---------|
| `<target-dir>` | where to create the project (new or empty); default: the current directory |
| `--group-id`, `--artifact-id`, `--package` | Maven coordinates and Java package; the artifact ID defaults to the directory name |
| `--ui <ui>` | the HTML UI: `none`, `htmx-hono`, `hono-in-front`, `hono-behind` or `jablona` |
| `--[no-]kafka`, `--[no-]avro`, `--[no-]validation`, `--[no-]openapi`, `--[no-]playwright` | the other Technologies and Techniques; `--avro` turns Kafka on; `--playwright` needs an HTML UI; `--openapi` goes with or without one, and with one it also makes the view-model routes spec first |
| `--choices <file>` | load the Choices from a `.tta-scaffolder.properties` file; flags override it. A file from before 2.0 has a key per HTML UI, such as `hono-behind=true`; the run stops and names the line to write instead, `ui=hono-behind`. A file from tta 0.18.0 or older may also say `java=25`, which is ignored; `java=21` stops the run, since 0.18.0 is the last version that supports Java 21 |
| `--verify` | run `./mvnw verify` (and the Playwright tests) once at the end |
| `--yes` | skip the confirm screen |
| `--non-interactive` | never ask, even on a terminal; what is not named is off |

Exit codes: `0` success; `1` any other failure (`n` at the confirm screen, git setup, a failing step, `--verify` failure); `2` a usage error or a missing Choice. If a step fails, the commits made so far are kept, and the error names the step and a command to reproduce the run.

### Repeating a run

Every generated project contains `.tta-scaffolder.properties`, which records its Choices and the Scaffolder version. To create the same project again, with or without changes:

```sh
tta shop2 --choices shop/.tta-scaffolder.properties --no-kafka
```

### Adding a Technology or Technique to an existing project

`tta diff` prints the patch that adds one or more Technologies or Techniques to a project generated by tta. It never changes the project itself. Run it through the project's `./ttaw`, which uses the tta version that generated the project, so the patch fits. `./ttaw` needs JBang and a POSIX shell.

They are `kafka` (a Technology), `avro` (an Avro channel on Kafka in and out; needs `kafka`), and `htmx-hono`, `hono-in-front`, `hono-behind`, `jablona`, `validation`, `openapi` and `playwright` (Techniques; `htmx-hono`, `hono-in-front`, `hono-behind` and `jablona` exclude each other, `playwright` needs one of the four, and `openapi` goes with each of them). Several go in one call: `--add hono-in-front,playwright`. `hono-in-front` and `hono-behind` also bring a `Dockerfile` for each of their two servers and an example `kubernetes/deployment.yaml`; the generated README's "Run on Kubernetes" shows how to try it on a local cluster. `htmx-hono` and `jablona` have one server, Quarkus, and bring neither.

#### Without conflicts

Example: add Kafka to the project `shop`.

1. Start from a clean working tree, so you can always go back:
   ```sh
   cd shop
   git status          # commit or stash your changes first
   ```
2. Write the patch to a file outside the project:
   ```sh
   ./ttaw diff --add kafka > ../add-kafka.patch
   ```
3. Check that it applies. No output means it does:
   ```sh
   git apply --check ../add-kafka.patch
   ```
4. Apply it, build, and commit:
   ```sh
   git apply ../add-kafka.patch
   ./mvnw verify
   git add -A && git commit -m "Add Kafka (inbound-kafka, outbound-kafka)"
   ```

The patch also updates `.tta-scaffolder.properties`, so the project keeps recording its Choices correctly.

#### With conflicts

If you changed files that the patch also changes, step 3 reports `patch does not apply`. Example: you added a "at most 20 persons" check to `ReservationReceiver.validate()`, and now you add validation, which replaces `validate()`.

1. Clean working tree and patch, as above:
   ```sh
   ./ttaw diff --add validation > ../add-validation.patch
   git apply --check ../add-validation.patch   # error: ReservationReceiver.java: patch does not apply
   ```
2. Apply it as a three-way merge. Git merges what it can and marks the rest:
   ```sh
   git apply --3way ../add-validation.patch
   git status          # UU = conflict, to resolve by hand
   ```
   This works because the original generated files are in your git history. Without that history (e.g. squashed), use `git apply --reject` and merge the `*.rej` files by hand.
3. Resolve each conflict. Edit the file and remove the `<<<<<<< ours` / `=======` / `>>>>>>> theirs` markers. Take tta's new code and carry your change over in the shape the Technology or Technique expects. In the example, the check moves into the domain value as `@Max(20)` on `Reservation.persons`. Note that it then also applies to the htmx form.
4. Mark the files resolved, build, and commit:
   ```sh
   git add <file>...
   ./mvnw verify       # also fix template tests whose data breaks your rules
   git commit -m "Apply validation"
   ```

To give up and go back to where you started: `git reset --hard`.

For larger edits, `./ttaw diff --add <technique> --target <dir>` also writes the complete target project to `<dir>`, so you can compare whole files. The `tta` skills (marketplace `svenemarket`) do these steps for you, including the judgment in step 3.

Every generated project has these steps in its own `docs/tta.md`, written for the tta version that generated it.

## Background

The Triptych architecture (TTA), its Technologies and its Techniques are defined in [svene/2026-12-06_tta](https://github.com/svene/2026-12-06_tta/blob/main/README.md); this repo realises them with Quarkus and Maven. They were first worked out in demo projects. They were then turned into Claude Code skills. The [skills repo](https://github.com/svene/2026-11-17_ai-skills) has a **Setup guide** skill that asks the same questions as the Scaffolder and chains the Technique skills, with an AI agent doing the work. The Scaffolder does the same for new projects with plain templates. The output is reproducible, and there is no AI in the loop. The Setup guide is retired. The skills now add Techniques to existing tta projects, from the patch `tta diff` prints, and run conformance checks.

The templates were imported once from the skills repo at commit `ccc6ad2`. Nothing is synced afterwards; this repo is the only source of truth for them. [src/main/resources/templates/SOURCE.md](src/main/resources/templates/SOURCE.md) maps each template layer to its skill.

References:
- [svene/2026-12-06_tta](https://github.com/svene/2026-12-06_tta/blob/main/README.md): the definition of TTA, its Technologies and its Techniques; terms in its [glossary](https://github.com/svene/2026-12-06_tta/blob/main/GLOSSARY.md). The demo repos below are where it was worked out.
- [docs/SPEC.md](docs/SPEC.md): what the Scaffolder does, with links to the decision tickets. The map is [issue #1](https://github.com/svene/2026-11-29_tta-scaffolder/issues/1).
- [svene/2026-11-17_ai-skills](https://github.com/svene/2026-11-17_ai-skills): the `tta` plugin's skills (Triptych, Kafka, htmx-hono, validation, Playwright). The templates were imported from here.
- [svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech](https://github.com/svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech): the multi-module Triptych architecture with one module per technology, including Kafka and validation. See its [Triptych concepts](https://github.com/svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech/blob/b2f849396eb60a3aae38918c7fab3033c93bb1d9/concepts.md).
- [svene/2026-07-03_quarkus_triptych-architecture-demo-sm](https://github.com/svene/2026-07-03_quarkus_triptych-architecture-demo-sm): the single-module variant, with the [hexagonal → Triptych naming](https://github.com/svene/2026-07-03_quarkus_triptych-architecture-demo-sm/blob/bab55362b7d2d8cbbae539e7e1e8f9ff6e0075af/readme.md#L7-L11).
- [svene/2026-09-03_hypermedia-quarkus-browser-hono](https://github.com/svene/2026-09-03_hypermedia-quarkus-browser-hono): htmx + Hono templates in the browser, and its Playwright tests.

## Contributing

Building, testing, the build matrix, bumping versions and releasing are described in [CONTRIBUTING.md](CONTRIBUTING.md).
