# Template source

Imported once, by hand, from the skills repo `svene/2026-11-17_ai-skills` at `main` commit
`ccc6ad2`. Nothing is synced afterwards; see `docs/SPEC.md` §5 and §6.

| Layer        | Skill                                                       | Commit message                     |
|--------------|-------------------------------------------------------------|------------------------------------|
| `bare`       | `bare-project`                                              | `Bare project <a> (Quarkus <v>, Java <j>)` |
| `triptych`   | `triptych`                                                  | `Apply triptych architecture`      |
| `kafka`      | `reference/kafka-only` branch of this repo (`c8ee9a5`)      | `Add Kafka (inbound-kafka)`        |
| `htmx-hono`  | `htmx-hono`                                                 | `Add htmx + Hono frontend`         |
| `validation` | `validation` (with `add-infrastructure.sh`)                 | `Apply validation`                 |
| `openapi`    | written by hand from a prototype, for `svene/2026-12-06_tta` issue #4 (ADR 0004) | `Apply OpenAPI` |
| `playwright` | `playwright`                                                | `Add Playwright browser tests`     |

The layer files were derived from the skills' script output for each state, with the project
names replaced by `{{groupId}}`, `{{artifactId}}`, `{{package}}` and `{{pkgPath}}`. The shared
files (`pom.xml`, `app-server/pom.xml`, `core/pom.xml`, `README.md`, `.gitignore`,
`application.properties`) were written by hand with sections.

A `.mustache` file whose render is empty produces no file. The validation layer uses this for
files that exist only with Kafka (`{{#kafka}}…{{/kafka}}`) or htmx + Hono
(`{{#htmxHono}}…{{/htmxHono}}`) chosen.
