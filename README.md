# TTA Scaffolder

A command-line tool that creates a new Quarkus multi-module project in the Triptych architecture (TTA), without AI. You choose the Java version and which Techniques you want: Kafka consumers, an htmx + Hono UI, "parse, don't validate" input validation and Playwright browser tests. You get a project whose `./mvnw verify` is green, with one git commit per step. Terms are defined in [GLOSSARY.md](GLOSSARY.md).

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

Or build it from source (needs Java 21 or newer) and define the command yourself:

```sh
./mvnw package
alias tta="java -jar $PWD/target/tta-scaffolder.jar"
tta shop
```

The examples below use `tta`.

Prerequisites for the Scaffolder:
- Java 21 or newer.
- git, with `user.name` and `user.email` set.

Prerequisites for the generated project:
- Java 21 or 25, whichever you chose.
- Docker, when it uses Kafka; the tests use a Dev Services broker.
- A system Node with `npm`, for Playwright only.

### Interactive

`tta shop` creates the project in `./shop`, which must be new or empty. On a terminal it asks for:
- group ID and artifact ID;
- Java package, suggested from the two IDs; a name without the group ID prefix is appended to the group ID;
- Java version, 21 or 25;
- yes or no for Kafka, htmx + Hono, validation and Playwright. Playwright is asked only after a yes to htmx + Hono.

It then shows the plan and the equivalent non-interactive command, and writes nothing until you answer `y`. The chain, with one commit per step:

```text
bare project → triptych → Kafka → htmx + Hono → validation → Playwright
               (always)   (each optional, in this order; Playwright needs htmx + Hono)
```

At the end it prints the commits and the commands to build and run the project.

### Non-interactive

Pass every Choice as a flag. A missing Choice is an error that lists the missing flags:

```sh
tta shop --group-id org.acme --artifact-id shop --package org.acme.shop \
  --java 25 --kafka --htmx-hono --validation --playwright --verify
```

| Flag | Meaning |
|------|---------|
| `<target-dir>` | where to create the project (new or empty); default: the current directory |
| `--group-id`, `--artifact-id`, `--package` | Maven coordinates and Java package; the artifact ID defaults to the directory name |
| `--java 21\|25` | Java version of the generated project |
| `--[no-]kafka`, `--[no-]htmx-hono`, `--[no-]validation`, `--[no-]playwright` | the Techniques; `--playwright` needs `--htmx-hono` |
| `--choices <file>` | load the Choices from a `.tta-scaffolder.properties` file; flags override it |
| `--verify` | run `./mvnw verify` (and the Playwright tests) once at the end |
| `--yes` | skip the confirm screen |
| `--non-interactive` | never ask, even on a terminal |

Exit codes: `0` success; `1` any other failure (`n` at the confirm screen, git setup, a failing step, `--verify` failure); `2` a usage error or a missing Choice. If a step fails, the commits made so far are kept, and the error names the step and a command to reproduce the run.

### Repeating a run

Every generated project contains `.tta-scaffolder.properties`, which records its Choices and the Scaffolder version. To create the same project again, with or without changes:

```sh
tta shop2 --choices shop/.tta-scaffolder.properties --no-kafka
```

### Adding a Technique to an existing project

`tta diff` prints the patch that adds Techniques to a project. It never changes the project itself:

```sh
cd shop
./ttaw diff --add kafka > add-kafka.patch            # ./ttaw runs the tta version that generated the project
git apply add-kafka.patch                            # if you haven't changed the files it touches
./ttaw diff --add validation --target /tmp/shop-new  # also writes the whole target tree
```

Techniques are `kafka`, `htmx-hono`, `validation` and `playwright` (which needs `htmx-hono`). If you have edited your code, the `tta` skills (marketplace `svenemarket`) apply the patch with judgment. `./ttaw` needs JBang and runs on POSIX shells only.

## Background

The Triptych architecture and its Techniques were first worked out in demo projects. They were then turned into Claude Code skills. The [skills repo](https://github.com/svene/2026-11-17_ai-skills) has a **Setup guide** skill that asks the same questions as the Scaffolder and chains the Technique skills, with an AI agent doing the work. The Scaffolder does the same for new projects with plain templates. The output is reproducible, and there is no AI in the loop. The Setup guide is retired. The skills now add Techniques to existing tta projects, from the patch `tta diff` prints, and run conformance checks.

The templates were imported once from the skills repo at commit `ccc6ad2`. Nothing is synced afterwards; this repo is the only source of truth for them. [src/main/resources/templates/SOURCE.md](src/main/resources/templates/SOURCE.md) maps each template layer to its skill.

References:
- [docs/SPEC.md](docs/SPEC.md): what the Scaffolder does, with links to the decision tickets. The map is [issue #1](https://github.com/svene/2026-11-29_tta-scaffolder/issues/1).
- [svene/2026-11-17_ai-skills](https://github.com/svene/2026-11-17_ai-skills): the `tta` plugin's skills (Triptych, Kafka, htmx-hono, validation, Playwright). The templates were imported from here.
- [svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech](https://github.com/svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech): the multi-module Triptych architecture with one module per technology, including Kafka and validation. See its [Triptych concepts](https://github.com/svene/2026-07-26_quarkus-hexagon-demo-mm-per-tech/blob/b2f849396eb60a3aae38918c7fab3033c93bb1d9/concepts.md).
- [svene/2026-07-03_quarkus_triptych-architecture-demo-sm](https://github.com/svene/2026-07-03_quarkus_triptych-architecture-demo-sm): the single-module variant, with the [hexagonal → Triptych naming](https://github.com/svene/2026-07-03_quarkus_triptych-architecture-demo-sm/blob/bab55362b7d2d8cbbae539e7e1e8f9ff6e0075af/readme.md#L7-L11).
- [svene/2026-09-03_hypermedia-quarkus-browser-hono](https://github.com/svene/2026-09-03_hypermedia-quarkus-browser-hono): htmx + Hono templates in the browser, and its Playwright tests.

## Contributing

Building, testing, the build matrix, bumping versions and releasing are described in [CONTRIBUTING.md](CONTRIBUTING.md).
