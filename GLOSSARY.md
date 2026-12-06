# Glossary

The Triptych architecture, its Technologies and its Techniques are defined in the [tta repo's glossary](https://github.com/svene/2026-12-06_tta/blob/main/GLOSSARY.md); its terms apply here unchanged: Triptych architecture, TTA, Technology, Technique, Technology module, Technique skill, tta Scaffolder. Kafka is a Technology; htmx + Hono, validation and end-to-end testing with Playwright are Techniques. Terms of the skills repo (`svene/2026-11-17_ai-skills`, its GLOSSARY.md) apply too: Bare project, Setup guide. This file adds the scaffolder's own terms.

**TTA**: Short for Triptych architecture.

**Scaffolder**: A program that creates a new Triptych architecture project from a set of choices, without AI. It covers what the Setup guide does for a fresh project; applying a Technology or Technique to an existing project stays with the Technique skills.
_Avoid_: generator (unless a term for a concrete tool, e.g. a Maven archetype)

**Choices**: The set of answers to the Setup guide's questions (group ID, artifact ID, package, Java version, and yes/no per Technology or Technique) that determines a generated project.
_Avoid_: answers (for the set as a whole)

**Choices file**: The record in a generated project of its Choices and of the Scaffolder version that produced it.
