# Glossary

The Triptych architecture, its Technologies and its Techniques are defined in the [tta repo's glossary](https://github.com/svene/2026-12-06_tta/blob/main/GLOSSARY.md); its terms apply here unchanged: Triptych architecture, TTA, Technology, Technique, Technology module, Technique skill, tta Scaffolder. Kafka is a Technology; htmx + Hono, Hono in front, Hono behind, Jablona, validation, OpenAPI and end-to-end testing with Playwright are Techniques. Terms of the skills repo (`svene/2026-11-17_ai-skills`, its GLOSSARY.md) apply too: Bare project, Setup guide. This file adds the scaffolder's own terms.

**TTA**: Short for Triptych architecture.

**Scaffolder**: A program that creates a new Triptych architecture project from a set of choices, without AI. It covers what the Setup guide does for a fresh project; applying a Technology or Technique to an existing project stays with the Technique skills.
_Avoid_: generator (unless a term for a concrete tool, e.g. a Maven archetype)

**Choices**: The set of answers to the Setup guide's questions (group ID, artifact ID, package, which HTML UI if any, and yes/no per other Technology or Technique) that determines a generated project.
_Avoid_: answers (for the set as a whole)

**Choices file**: The record in a generated project of its Choices and of the Scaffolder version that produced it.

**Library module**: A Maven module `lib-<technology>` of a generated project that holds code the project's Technology modules of one Technology share, inbound and outbound alike. A generated project has none; the project adds one for its own shared code (the RFC 9457 problem details come from the `tta-http` library of tta-libs). It is no part of the triptych (core, inbound, outbound): it holds only `cross.*` code and no Receivers, SPIs, Handlers or Services, and it may depend on core and the Technology's framework but never on a Technology module. `ArchitectureTest` checks these rules.
_Avoid_: shared module, common module, `inbound-http-problem` (its name before 0.14.0)

**Menu**: The navbar at the top of a generated project's HTML UI, one entry per page. It is drawn from the Page table, in the table's order: by the Front server under Hono in front, by the Render server under Hono behind, by Quarkus under Jablona, in the browser under htmx + Hono. An entry is a link to its Page URL, which htmx boosts: it swaps the whole body and pushes the URL.
_Avoid_: nav, navigation bar (in prose)

**Default page**: The page a generated project's HTML UI shows for `/`: the first entry of the Page table, by rule, to which `/` redirects: the Front server under Hono in front, Quarkus under htmx + Hono, Hono behind and Jablona. In the generated projects it is the Restaurant page.
_Avoid_: home page, start page

**Restaurant page**: The default page of a generated project's HTML UI, from the slices `feature.reservation` and `feature.order`: the reservation form, the waiting requests (each shown until it is confirmed with a table or declined: the server pushes `ReservationConfirmed`, and the row polls in case the signal is lost) and the occupied tables, each with its order form, its orders and "Guests leave". It stores what it receives.

**Tables page**: The second page of a generated project's HTML UI: the five tables, free or occupied, and the reservation history with times.

**Kitchen page**: The third page of a generated project's HTML UI: every order with its table and status ("sent", or "in the kitchen"); with Kafka, the OrderReceived Server push refreshes it.
