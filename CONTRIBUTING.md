# Contributing

The design is in [docs/SPEC.md](docs/SPEC.md); words are defined in [GLOSSARY.md](GLOSSARY.md).

## Build and test

```sh
./mvnw verify          # unit tests, golden trees, git flow, template lint; no Docker
java -jar target/tta-scaffolder.jar --help
```

The tests need git with `user.name` and `user.email` set; the git flow test uses its own temp config.

| What | Where |
|------|-------|
| Code | `src/main/java/io/github/svene/ttascaffolder/` |
| Templates, one folder per layer, plus those the HTML UIs share (`Step.templateDirs()`) | `src/main/resources/templates/<layer>/` |
| Where the templates came from | `src/main/resources/templates/SOURCE.md` |
| Golden trees, one per state | `src/test/resources/golden/<state>/` |
| Planted cases | `src/test/resources/verify-fails/<state>/<case>/` |

## Changing templates

1. Edit the layer under `src/main/resources/templates/`. Use spec Mustache only: `{{name}}`,
   `{{#name}}`, `{{^name}}` and `{{/name}}`, where each name is a key of `Model.model(...)`.
   `TemplateLintTest` rejects anything else. Logic belongs in `Model.model(...)`, not in templates.
2. Rewrite the golden trees and review the diff. It is the change to generated code:

   ```sh
   ./mvnw verify -Dgolden.update=true
   git diff --stat src/test/resources/golden
   ```
3. If `PlantedCaseTest` fails in that run, it names each planted case whose edits no longer fit the
   generated code: update those `edits` files (see "Planted cases" below).
4. Run the build matrix for one to three states you touched (see below). CI runs the PR set on the PR,
   and all of them for the release tag.

## Build matrix

**CI runs a smaller set of states on the PR and the full matrix only for a release tag. Locally, run
`./mvnw verify` plus one to three affected states**, e.g. `bin/matrix kafka htmx-hono+validation`.

`bin/matrix` generates each state with the jar, non-interactively, and runs the generated
project's own `./mvnw verify`, plus `npm ci && npm run install:browsers && npm test` in
`e2e-playwright` where Playwright is chosen.
With an HTML UI it then checks the Message catalogs (`check_catalogs`): the shipped `de.json` has no
gaps, and a gap and an unused code each give a warning while the build passes. For Jablona, Maven checks the catalogs, not npm. A planted case must
fail the build, so it cannot check that.

```sh
bin/matrix                          # the default set
bin/matrix --all                    # all 77 states, whole
bin/matrix kafka+validation triptych
MATRIX_WORK=/tmp/m bin/matrix bare  # keep the generated projects in /tmp/m
bin/matrix -j 3                     # three states at a time
bin/matrix htmx-hono.1of3           # the first of three parts of htmx-hono
```

With `-j N` above 1, each state writes its output to `<work>/<state>.out`, and the
Playwright steps of the states run side by side. Each state gets ports of its own (`E2E_PORT`,
`E2E_QUARKUS_PORT` for the Quarkus behind a Front server, `E2E_RENDER_PORT` for a Render server; the
generated `server.ts` reads them), and a local Maven repo of its own under `<work>/m2/` that reads
what it lacks from `~/.m2`, since dev mode's `mvnw install` writes `org.acme:shop` for every state.
Each test run gets a Kafka broker of its own (`QUARKUS_KAFKA_DEVSERVICES_SHARED=false`), since all states have
the same app name and topics. A Playwright run that fails with Chromium's `ERR_NETWORK_CHANGED`
(another state's Testcontainers adding or removing a Docker network) runs once more; any other
failure stands. The longest states start first (many planted cases, Playwright, Kafka), so that
none of them starts last. Measured on 14 cores: six states took 638 s with `-j 1` and 396 s with
`-j 3`, the default set 720 s with `-j 3`, and `--all` 1023 s with `-j 4`. One `./mvnw verify`
keeps about four cores busy, so `-j 3` nearly fills such a machine, and a state's planted cases
run one after another, so the longest state (`htmx-hono`, 30 cases; about 12 min when it had 24) is the floor,
which is why CI runs it in parts.

The default set is every state that has planted cases (the folders under
`src/test/resources/verify-fails/`) plus `kafka+htmx-hono+validation+openapi+playwright`,
`kafka+hono-in-front+validation+openapi+playwright`, `kafka+hono-behind+validation+openapi+playwright` and
`kafka+jablona+validation+openapi+playwright`: 28 states that take about 60% of the time of all 77, and every planted case runs. A new planted case for another state adds that state to it.

State names are the folder names under `src/test/resources/golden/`. Kafka states need Docker
(Quarkus Dev Services start a broker) and are skipped without it. Playwright states need Node.

CI (`.github/workflows/ci.yml`) runs `./mvnw verify` and then, on JDK 25, one matrix job per state or part:

| Trigger | Matrix |
|---------|--------|
| PR | the PR set: 29 states, 36 jobs (`matrix`) |
| push to `main` | none, only `build` and `warm`; a cache saved on `main` is visible to every PR and tag |
| tag `v*` | the full matrix: 55 states, 62 jobs (`matrix` and `matrix-rest`) |

**The PR set** is every state that has a folder in `verify-fails/`, and every state that no other state has all
options of and more. So each planted case runs on every PR, and so does each UI with every option. Generated files
that only the other 26 states have are compared with the golden trees on the PR and built for the tag.

`main` needs no matrix as long as the merged tree is the one the PR tested, so bring a branch up to date with
`main` before merging it. The job `pr-ok` is green only if `build`, `warm` and `matrix` succeeded: one check with a
fixed name for a branch rule to require.

`MatrixStatesTest` fails when `ci.yml` and these rules disagree, e.g. when a state gets its first planted case:
then add the state to `matrix`, and take it out of `matrix-rest` if it is there. Both lists are
sorted longest job first.

Two things make the full matrix 62 jobs for 77 states:

- A state is left out if its `+playwright` twin exists and it has no folder in `verify-fails/`:
  Playwright only adds files, and the twin's job runs the same `./mvnw verify` first.
- `htmx-hono`, `htmx-hono+playwright`, `hono-behind`, `kafka` and `jablona` run in parts, named `<state>.<N>of<M>`, e.g.
  `htmx-hono.1of3`. A part generates the project and runs the clean steps, then only the cases
  whose index in glob order, counting from 0, is N-1 modulo M. A new case lands in one part by
  itself. List every part `1ofM` … `MofM` in `ci.yml`; the test checks it.

`bin/matrix htmx-hono.1of3 htmx-hono.2of3 htmx-hono.3of3` runs a state's parts, whose `passed:`
lines together hold each case once.

The `warm` job fills one Maven cache for all matrix jobs, and only when a template `pom.xml` or the
Maven wrapper changed; the matrix jobs only restore it.

### The Kubernetes example

No check deploys `kubernetes/deployment.yaml` of `hono-in-front` or `hono-behind`. After changing one, or a Dockerfile,
a port or a health path, generate a project and follow its README, "Run on Kubernetes", once on k3d.

### A native image

No check builds one. After changing how Jablona renders or what is registered for reflection, or after a bump of Quarkus,
Jablona or tta-libs, generate `jablona+validation` and
`jablona+validation+openapi` and build them as their README, "Build and run", says. Compare pages,
fragments, problem details and both languages with the JVM build. After changing the Kafka or Avro modules' message types
or serializers, or after a bump of Quarkus, do the same with `kafka+avro+validation` and compare its topics, the
dead-letter topics included.

### Browsers other than Chromium

The generated Playwright suite runs in Chromium only. After changing the htmx extensions or the push channel, run it once
in Firefox: `npx playwright install firefox` and a copy of `playwright.config.ts` with `devices["Desktop Firefox"]`.

### Planted cases

A planted case is a violation that the generated project's own build must catch. After a state passes,
`bin/matrix` plants each of its cases, `src/test/resources/verify-fails/<state>/<case>/`, in the clean
project and runs the same steps, which must fail. A case holds:

- `expect`: regexes, one per line, that must match the output. `#` starts a comment; a line `!<regex>`
  must not match.
- `edits` (optional): changes to files of the clean project.
- any other file: a new file, at its path in the project. A file that the clean project already has is
  an error: change it with an edit.

An `edits` file looks like a diff without line numbers. Each edit starts with `@@ <file>`, followed by
lines to remove (`-`), lines to add (`+`) and unchanged lines (a space) that show the place:

```diff
# Optional comment.
@@ core/src/main/java/org/acme/shop/Example.java
-import io.smallrye.common.annotation.RunOnVirtualThread;

@@ app-server/src/main/resources/application.properties
 %test.some.key=true
+%dev.kafka.bootstrap.servers=localhost:9092
```

- The `-` and space lines together are the text to replace. They are whole lines, and the file must
  hold them exactly once. If it does not, the case fails, naming the case and the file: in
  `PlantedCaseTest` (part of `./mvnw verify`) and in `bin/matrix`.
- Keep an edit to the fault itself, with a space line only where the place is not clear without it.
- Blank lines and lines starting with `#` are skipped; write a blank line of the file as a lone `-` or `+`.
- Edits of one file apply in order, each to the result of the one before.

`PlantedCase.java` in the test sources does the planting, for both the test and `bin/matrix`.

## Bumping a dependency version

Versions are literals in the templates that use them: pom `<properties>`, `package.json` and its
lock file, `maven-wrapper.properties`, and vendored folder names such as
`…/js/htmx/4.0.2/htmx.js`. There is no Renovate or Dependabot, so bumps are made by hand:

1. Change the literal(s).
   - For npm, regenerate the lock file with `npm install` in that template folder. The
     `inbound-http-json-vm` `package.json`, shared by the HTML UIs, is a template
     (`package.json.mustache`). Generate a project, run `npm install` in its `inbound-http-json-vm/`,
     and copy the new `package-lock.json` back into
     `src/main/resources/templates/hono-templates/inbound-http-json-vm/package-lock.json.mustache`.
     That template holds two lock files, `{{^openapi}}…{{/openapi}}{{#openapi}}…{{/openapi}}`,
     since OpenAPI adds openapi-typescript and drops typescript-generator's toolchain: regenerate
     each from a project without and one with `--openapi`. The same goes for
     the `ui-hono/` of `hono-in-front` and `hono-behind` (`src/main/resources/templates/ui-hono/ui-hono/`); keep its
     `hono` version equal to the one in `inbound-http-json-vm`, since both packages import it.
     Jablona has no npm package.
   - For a vendored file, rename the folder and update every reference to it. htmx and Bulma are vendored twice: in
     `htmx-hono` and, for the UIs rendered on a server, in `vendored-assets/{{assetsDir}}/`.
   - Jablona's version is `jablona.version` in `bare/pom.xml.mustache`, for the library, its Quarkus extension and the
     Maven plugin alike.
   - The Node version is `node.version` in two poms, `inbound-http-json-vm/pom.xml` (in `http-json-vm`) and
     `ui-hono/pom.xml`, and the base image in `ui-hono/Dockerfile`. Keep them equal; the Java base image is in `app-server/src/main/docker/Dockerfile.jvm`.
2. Rewrite the golden trees: `./mvnw verify -Dgolden.update=true`.
3. Open the PR and get it green in CI.
4. Release (below). A release with only version bumps is a patch release.

### Trying an unreleased tta-libs

When a change here needs a new [tta-libs](https://github.com/svene/2026-12-18_tta-libs) API, try it
against a local snapshot before tta-libs is released:

1. In tta-libs, run `mvn install`. It puts `X.Y.Z-SNAPSHOT` into `~/.m2`.
2. Here, run the states that use it:
   `MAVEN_ARGS="-Dtta-libs.version=X.Y.Z-SNAPSHOT" bin/matrix <state>`. The override reaches the
   generated projects, so the templates and golden trees stay on a released version.
3. If something is missing, fix it in tta-libs and repeat.
4. Once the states pass, release tta-libs, then bump `tta-libs.version` in `bare/pom.xml.mustache`
   as above and open the PR.

CI cannot see your `~/.m2`: a PR that needs the new API stays red until the release is on Maven
Central. `~/.m2` holds one build per snapshot version, so the last `mvn install` wins.

An unreleased Jablona is tried the same way, with `-Djablona.version=X.Y.Z-SNAPSHOT`.

### Moving to the next Java LTS

There is one Java version, for the Scaffolder and the generated projects alike. At the next LTS, move
to it instead of offering two. Change it in:

- `pom.xml` (`maven.compiler.release`) and the `java-version`s in `.github/workflows/ci.yml`;
- the templates `bare/pom.xml.mustache` (`maven.compiler.release`) and `bare/dot-sdkmanrc.mustache`
  (the SDKMAN JDK id);
- `Step.JAVA_VERSION`, which the first commit's message and the confirm screen show;
- `ChoicesFile.checkJava`, which decides what happens to the `java` key of an older Choices file.

## Releasing

The version is semver `X.Y.Z`. The same version is recorded as `scaffolder-version` in every
generated project's `.tta-scaffolder.properties`.

| Bump | When |
|------|------|
| major | a flag is removed or renamed, an exit code's meaning changes, a Choices file key changes, or `./ttaw` or `tta diff` changes incompatibly (the skills build on both) |
| minor | a new flag, a new Technology or Technique, or another change to generated code |
| patch | a release with only version bumps |

Wording (prompts, screens, reports, errors) is not part of the stable interface.

1. On `main`, after the PR's green run, set the release version:
   `./mvnw versions:set -DnewVersion=X.Y.Z -DgenerateBackupPoms=false`, then commit as
   `Release X.Y.Z`.
2. Tag and push: `git tag vX.Y.Z && git push origin main vX.Y.Z`.
3. CI runs the build and the full matrix for the tag. When they are green, it checks that the
   tag matches `java -jar tta-scaffolder.jar --version` and publishes `tta-scaffolder.jar` as a
   GitHub Release asset.
   This is the first full run, so it can fail where the PR did not, and then nothing is published. For a flake (a
   container start, a download, a browser timeout), rerun the failed jobs: `gh run rerun <run> --failed`. For a real
   fault, fix it in a PR and release the next version; do not move the tag.
4. Set the next snapshot version (`X.Y.(Z+1)-SNAPSHOT`), commit as `Start X.Y.(Z+1)-SNAPSHOT` and push.

CI skips a push to `main` whose last commit message starts with `Release ` or `Start `: the tag's run
tests the release commit, and the snapshot commit changes only the version. Start no other commit
message on `main` with these words.

`jbang-catalog.json` points the alias `tta` at
`releases/latest/download/tta-scaffolder.jar`. `jbang tta@svene` finds it through the catalog
repo [svene/jbang-catalog](https://github.com/svene/jbang-catalog), whose alias `tta` points to
`tta@svene/2026-11-29_tta-scaffolder`. So a new release needs no change to either catalog.
