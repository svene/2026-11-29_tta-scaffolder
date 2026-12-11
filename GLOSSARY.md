# Glossary

The Triptych architecture, its Technologies and its Techniques are defined in the [tta repo's glossary](https://github.com/svene/2026-12-06_tta/blob/main/GLOSSARY.md); its terms apply here unchanged: Triptych architecture, TTA, Technology, Technique, Technology module, Technique skill, tta Scaffolder. Kafka is a Technology; htmx + Hono, validation and end-to-end testing with Playwright are Techniques. Terms of the skills repo (`svene/2026-11-17_ai-skills`, its GLOSSARY.md) apply too: Bare project, Setup guide. This file adds the scaffolder's own terms.

**TTA**: Short for Triptych architecture.

**Scaffolder**: A program that creates a new Triptych architecture project from a set of choices, without AI. It covers what the Setup guide does for a fresh project; applying a Technology or Technique to an existing project stays with the Technique skills.
_Avoid_: generator (unless a term for a concrete tool, e.g. a Maven archetype)

**Choices**: The set of answers to the Setup guide's questions (group ID, artifact ID, package, Java version, and yes/no per Technology or Technique) that determines a generated project.
_Avoid_: answers (for the set as a whole)

**Choices file**: The record in a generated project of its Choices and of the Scaffolder version that produced it.

**Library module**: A Maven module `lib-<technology>` of a generated project that holds code the project's Technology modules of one Technology share, inbound and outbound alike (`lib-http`: the RFC 9457 problem details in `cross.problem`). It is no part of the triptych (core, inbound, outbound): it holds only `cross.*` code and no Receivers, SPIs, Handlers or Services, and it may depend on core and the Technology's framework but never on a Technology module. `ArchitectureTest` checks these rules.
_Avoid_: shared module, common module, `inbound-http-problem` (its name before 0.14.0)

**Menu**: The navbar at the top of a generated project's HTML UI, one entry per page. Under Hono in front the Front server draws it from the Page table, in the table's order, and an entry pushes its Page URL. Under htmx + Hono it is written in `index.html`, and an entry swaps `main#app` with the page's static fragment `pages/<page>.html` and pushes no URL.
_Avoid_: nav, navigation bar (in prose)

**Default page**: The page a generated project's HTML UI shows for `/`: the first entry of the Page table, by rule, which the Front server redirects `/` to (Hono in front), or the page `index.html` loads into `main#app` (htmx + Hono). In the generated projects it is the Restaurant page.
_Avoid_: home page, start page

**Restaurant page**: The default page of a generated project's HTML UI: the table reservation (`feature.reservation`) and, with Kafka, the order section (`feature.order`). It stores what it receives.

**Frontend demo page**: The second page of a generated project's HTML UI, at `/frontend-demo` under Hono in front, from the slice `feature.frontenddemo`. It shows how a form's errors reach the browser, in three sections: field validation (the browser's check from the Field constraints, the server's 400 at the field), a rule across fields and a Business rule (`to` after `from`, 400 at `to`; the name `taken`, 409 at `name`), and the error banner (an Action whose Handler throws, a 500). It stores nothing: the slice has a Handler but no SPI and no outbound adapter.
_Avoid_: demo page, playground
