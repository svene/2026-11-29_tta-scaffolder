# How would TypeScript and Kotlin Scaffolders be distributed and run?

Research for issue #3 of this repo. Research date: 2026-11-29. Every claim cites the owning project's own documentation or release page. Claims that could not be confirmed from a primary source are marked **(unverified)**.

Baseline assumed: the user has a JDK and git; a system Node exists only because of Playwright. (On this dev machine: JDK 25.0.5.1, Node 26.2.0, Bun 1.3.9, JBang 0.137.0.)

## 1. TypeScript

### 1.1 Node + `npx` / `npm create`

- `npm init <name>` is defined as `npx create-<name>`: "`npm init foo` -> `npm exec create-foo`"; scoped: "`npm init @usr` -> `npm exec @usr/create`". Version tags carry over (`npm init foo@latest`). Source: [npm init docs](https://docs.npmjs.com/cli/v11/commands/npm-init).
- `npm exec` installs the package into the npm cache and puts it on `PATH`. If it is not already a local dependency, "a prompt is printed"; `--yes` skips it, and it is assumed when stdin is not a TTY or in CI. Source: [npm exec docs](https://docs.npmjs.com/cli/v11/commands/npm-exec). That docs page lists only `<pkg>[@<version>]` specs, so running straight from a git URL via `npx` is **(unverified)** here, even though `npm install` accepts `github:user/repo[#commit-ish]` ([npm install docs](https://docs.npmjs.com/cli/v11/commands/npm-install)).
- What must be on the machine: Node with npm. Node 26 is the "Current/LTS" line as of Nov 2026 (v26 and v24 and v22 show as LTS, v20 and v25 are EOL; [Node release table](https://nodejs.org/en/about/previous-releases)). Node 26 reached LTS in October 2026 and is EOL in April 2029; from Node 27 on there is one major per year, every release becomes LTS, 36 months total support ([Node release schedule post](https://nodejs.org/en/blog/announcements/evolving-the-nodejs-release-schedule)).
- Running TypeScript without a build step: type stripping is on by default since v23.6.0/v22.18.0 and stable since v25.2.0/v24.12.0, but only for erasable syntax (no enums, runtime namespaces, parameter properties), imports need the `.ts` extension, `tsconfig.json` is ignored, and files under `node_modules` are not stripped ([Node TypeScript docs](https://nodejs.org/api/typescript.html)). So a *published* package must ship compiled JS (or be consumed from source only by running it from a checkout).
- Publishing: npm registry. Trusted publishing from GitHub Actions via OIDC needs npm CLI >= 11.5.1 and Node >= 22.14.0, no stored token, and generates provenance for public packages from public repos ([npm trusted publishers](https://docs.npmjs.com/trusted-publishers)). Alternative: install from GitHub; `prepare` scripts run for git installs ([npm install docs](https://docs.npmjs.com/cli/v11/commands/npm-install)), so a TS project could build on install, at the cost of installing devDependencies on the user's machine.
- User command would be e.g. `npm create tta-scaffolder@latest` or `npx @scope/create-tta`. Note `npm init` caches and a globally installed `create-*` takes precedence ([npm init docs](https://docs.npmjs.com/cli/v11/commands/npm-init)); pin with `@latest`.

### 1.2 Node Single Executable Application (SEA)

- Stability 1.1 "Active development"; `node --build-sea sea-config.json` (since v25.5.0) injects one bundled script into a copy of the `node` binary. Only one script runs; `require`/`import` load built-ins only unless you bundle, use `createRequire`, or the (Stability 1.0) VFS. Assets can be embedded via `assets`. Cross-platform builds must disable code cache and snapshot; the blob and the target binary must be the same Node version. Source: [Node SEA docs](https://nodejs.org/api/single-executable-applications.html).

### 1.3 Bun

- Runtime facts: latest release is Bun v1.4.5 (19 Nov 2026) per [Bun releases](https://github.com/oven-sh/bun/releases) (local install is 1.3.9, i.e. already behind). Anthropic announced it is acquiring Bun; "Bun will remain open source and MIT-licensed" ([Anthropic announcement](https://www.anthropic.com/news/anthropic-acquires-bun-as-claude-code-reaches-usd1b-milestone)).
- `bun build --compile` produces a single executable that embeds the runtime. Cross-compile targets (`--target`): linux x64/arm64 (glibc and musl), windows x64/arm64, darwin x64/arm64. Files embed via `with { type: "file" }` or `--asset <dir>`; embedded files are read-only (`EROFS` on write), only regular files are embedded (no symlinks, no empty dirs). macOS needs codesigning to avoid Gatekeeper warnings. Source: [Bun single-file executable docs](https://bun.com/docs/compiler/executables.md).
- Consequence: a template tree can be embedded and written out to disk, but the user must download a platform-specific binary (up to six per release) from GitHub Releases or similar; there is no registry-level "run it" story like npx. Binary size and startup were **not** verified from the docs.
- A Bun-built npm package would still need Bun on the machine unless it is the compiled binary.

### 1.4 Deno (for completeness; the map already excludes it)

- Not deprecated. Deno 2.9 is the current LTS line, maintained until 2027-01-31; stable minors about every 12 weeks ([Deno stability and releases](https://docs.deno.com/runtime/fundamentals/stability_and_releases.md)).

### 1.5 Golden-file / snapshot testing (TypeScript)

- `node:test` (Stability 2 stable): `t.assert.snapshot(value)`, no longer experimental since v23.4.0; update with `--test-update-snapshots`; one `.snapshot` file per test file ([Node test runner docs](https://nodejs.org/api/test.html#snapshot-testing)). Snapshots are serialized values, not directory trees; tree comparison would be hand-written (e.g. snapshot a sorted `{path: content}` map).
- Bun test: `toMatchSnapshot`, `toMatchInlineSnapshot`, `toMatchFileSnapshot` (value vs. a separate file), `bun test --update-snapshots`; in CI it does not write new snapshots ([Bun snapshots](https://bun.com/docs/test/snapshots.md)).
- Vitest: `toMatchSnapshot`, `toMatchInlineSnapshot`, `toMatchFileSnapshot` (arbitrary extension, good for per-file goldens), `vitest -u`; in CI mismatches, missing and obsolete snapshots fail ([Vitest snapshot guide](https://vitest.dev/guide/snapshot.html)).

## 2. Kotlin

### 2.1 JBang

- Install: `curl -Ls https://sh.jbang.dev | bash -s - app setup`, or SDKMAN (`sdk install jbang`), Homebrew, asdf, Scoop/Chocolatey, an npm wrapper (`npx @jbangdev/jbang`), pip/uv, Docker, GitHub Action; zero-install via `curl ... | bash -s - <args>` ([JBang installation](https://www.jbang.dev/documentation/jbang/latest/installation.html)).
- JDK: JBang uses Java from `PATH`/`JAVA_HOME`; otherwise it downloads Eclipse Temurin; Java 8+ required, 17+ recommended ([JBang docs](https://www.jbang.dev/documentation/jbang/latest/index.html)). With a JDK already present, nothing extra is downloaded for the JDK.
- Kotlin scripts: `.kt` is a supported source type; directives `//KOTLIN <version>`, `//DEPS`, `//SOURCES` (extra files, compiled together), `//FILES` (resources copied to the execution directory), `//JAVA` ([script directives](https://www.jbang.dev/documentation/jbang/latest/script-directives.html)). The compiler is fetched by JBang on first use; the default Kotlin was upgraded to 2.3.10 in v0.138.0 ([JBang releases](https://github.com/jbangdev/jbang/releases)). Whether a multi-file template tree is practical via `//FILES` was not verified; resources inside a dependency jar are the safer route **(unverified)**.
- Catalogs and aliases: `jbang <alias>@<user>` resolves `jbang-catalog.json` from the GitHub repo `<user>/jbang-catalog` (default branch; searched on GitHub, GitLab, Bitbucket in that order); `jbang alias add`, `jbang catalog add` ([aliases and catalogs](https://www.jbang.dev/documentation/jbang/latest/alias_catalogs.html)). So `jbang tta@svene` would work with a repo `svene/jbang-catalog`.
- `jbang app install <alias|URL|file>` installs a command into `~/.jbang/bin` (on PATH after `jbang app setup`); update by `--force` reinstall; `app list`, `app uninstall` ([app installation](https://www.jbang.dev/documentation/jbang/latest/app-installation.html)). JBang can also launch a JAR "locally, via HTTP/HTTPS download, or in a Maven repository" ([JBang docs](https://www.jbang.dev/documentation/jbang/latest/index.html)), so the Scaffolder could be a published jar run by Maven coordinates.
- Trust: running a remote script from an untrusted URL prompts (run once vs. trust; prompt times out after 10 s); `jbang trust add <url>`; stored in `~/.jbang/trusted-sources.json` ([remote execution](https://www.jbang.dev/documentation/jbang/latest/remote-execution.html), via search snippet; page itself not read in full).
- Maintenance: v0.143.0 on 2026-10-30; releases roughly every 1-2 months through 2026 ([JBang releases](https://github.com/jbangdev/jbang/releases)). It is still 0.x versioned and, per the releases page, no 1.0 yet.

### 2.2 Plain jar

- A fat jar run with `java -jar` needs only the JDK the user already has, plus a way to obtain the jar (GitHub Release, Maven Central, or via JBang by coordinates). The platform-neutral jar is one artifact for all OSes. (The `java -jar` behaviour is standard JDK; not separately cited.) A JDK on PATH is the same baseline as the generated Quarkus project itself needs, so no new prerequisite is added.
- Kotlin runtime cost: Kotlin stdlib in the jar. Kotlin 2.4.0 can emit Java 26 bytecode ([What's new in Kotlin 2.4](https://kotlinlang.org/docs/whatsnew24.html)); JDK 25 compatibility is not stated on that page (Kotlin 2.x has targeted 25 earlier **(unverified)**).

### 2.3 GraalVM native-image

- Produces a native executable for the specific OS and architecture where it is built; needs a local C toolchain (gcc, glibc-devel, zlib on Linux; Xcode CLT on macOS; MSVC + Windows SDK on Windows); closed-world assumption means reflection and resources must be declared via metadata ([Native Image docs](https://www.graalvm.org/latest/reference-manual/native-image/)). The docs read do not mention cross-compilation, so the practical consequence (one CI runner per OS/arch) is inferred, **(unverified)**.
- Status: GraalVM 25.6.5.1 released 2026-11-24; monthly feature releases, quarterly CPUs; 25.7.0 planned 2027-01-26 ([GraalVM release calendar](https://www.graalvm.org/release-calendar/)). Active.
- End users need nothing installed, but the maintainer needs per-platform native builds; a Scaffolder that mostly reads templates and writes files is a modest native-image target, though reflection-heavy libraries (prompt libs, serialization) add configuration work.

### 2.4 Kotlin maintenance

- Kotlin 2.4.21 (2026-10-08) is current; 2.4.0 came 2026-06-03; 2.5.0 is planned for December 2026; each line has an 18-month support window (2.4 until 2027-12-03) ([Kotlin releases](https://kotlinlang.org/docs/releases.html)). Kotlin 2.4 is compatible with Gradle 7.6.3 through 9.5.0 and the Maven plugin derives the JVM target from `maven.compiler.release` ([What's new in Kotlin 2.4](https://kotlinlang.org/docs/whatsnew24.html)). Note: Maven-plugin execution of Kotlin *scripts* (`KotlinScriptMojo`) was removed; unrelated to JBang.

### 2.5 Golden-file / snapshot testing (Kotlin/JVM)

- No snapshot matcher is built into `kotlin-test` or JUnit; the usual route is a library. ApprovalTests.Java (JUnit 3/4/5, TestNG; "tested on Java 1.8, 17, 21, 24, 25, 26"; version 32.2.0 in its README; a Kotlin starter is linked; `verifyAll` for several values in one file) ([ApprovalTests.Java](https://github.com/approvals/ApprovalTests.Java)). Directory-tree verification is not documented there. Other options (Kotest, hand-rolled tree diff with JUnit) were not checked against primary sources.
- Golden tree testing for a generator is typically a short helper: generate into a temp dir, compare to a checked-in expected tree, and offer an "update goldens" mode. That is plain file I/O in either stack.

## 3. Comparison

| Aspect | TS on Node (`npm create`) | TS on Bun compiled binary | Kotlin via JBang | Kotlin plain jar | Kotlin GraalVM native |
|---|---|---|---|---|---|
| User must already have | Node + npm (not guaranteed; Playwright-only today) | nothing (per-platform download) | JBang (installs easily; uses existing JDK) | JDK (already baseline) | nothing (per-platform download) |
| Run command | `npm create x@latest` / `npx` | `./tta-scaffolder` | `jbang tta@svene` or `jbang app install` | `java -jar tta.jar` | `./tta` |
| Distribution channel | npm registry (OIDC trusted publishing) or GitHub | GitHub Releases, up to 6 targets | GitHub repo `jbang-catalog` + source or Maven coordinates | GitHub Releases / Maven Central | GitHub Releases, one build per OS/arch |
| Update story | `@latest` each run | re-download | `jbang app install --force` or fresh run | re-download | re-download |
| Template embedding | in package files | `--asset` / `type: "file"`, read-only | classpath resources in jar (`//FILES` unverified for trees) | classpath resources | needs resource metadata |
| First-run cost | npm fetch | none | JBang + Kotlin compiler fetch + compile | none | none |
| Maintainer build effort | compile TS, publish | cross-compile in one runner | none beyond pushing source | build jar | native toolchain per platform |
| Snapshot testing | `node:test`, Vitest, Bun test built in | same (Bun test) | JUnit + library or helper | same | same |
| Runtime status late 2026 | Node 26 LTS, 24 and 22 LTS, 20 EOL | Bun 1.4.5, Anthropic-owned, MIT | JBang 0.143.0, active, 0.x | JDK 25 LTS | GraalVM 25.6.5.1, monthly |

## 4. Implications for the decision (neutral)

- The only stack that adds **no new prerequisite** for the stated baseline user is Kotlin as a plain jar (JDK already present) or a prebuilt binary (Bun-compiled or GraalVM). TypeScript via `npm create` needs Node, which today is only a Playwright dependency; the prompt "Playwright only with htmx + Hono" means Node may be absent for users who skip that Technique.
- JBang is the lightest Kotlin "run from a catalog" route, but adds one tool (JBang itself) and first-run compile time; it is 0.x but actively released.
- TypeScript's strongest distribution story is the npm registry plus `npm create`; its Node native TS execution has restrictions (erasable syntax only, `.ts` import extensions) that matter for source-run use but not for a compiled package.
- Single-binary routes (Bun compile, GraalVM) remove prerequisites but make the maintainer ship per-platform artifacts; Node SEA is still marked early (Stability 1.1).
- Snapshot testing is first-class in the TS runners (Node, Vitest, Bun) at value level; on JVM it needs a library or a small helper. Either stack needs a small helper for whole-tree comparison.
- Deno is not deprecated (2.9 LTS until 2027-01-31); its exclusion in the map is a preference, not a maintenance issue.
- Bun is Anthropic-owned (stays MIT); Node 26 and Kotlin 2.4 are both within support through the project's expected horizon.
- Open items to verify if the decision depends on them: `npx` straight from a GitHub URL, `//FILES` for template trees under JBang, Bun binary size and startup, GraalVM cross-compilation support, Kotlin/JDK 25 compatibility statement.
