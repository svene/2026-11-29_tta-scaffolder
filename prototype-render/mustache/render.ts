// PROTOTYPE (throwaway): render the SAME Mustache templates as render.java, with mustache.js under Bun.
// Run: bun prototype-render/mustache/render.ts   → writes prototype-render/out/mustache-ts/{none,full}/...
import Mustache from "mustache@4.2.0";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";

Mustache.escape = (s: string) => s; // generating code, not HTML

type Choices = { groupId: string; artifactId: string; pkg: string; kafka: boolean; htmxHono: boolean; validation: boolean };

// All logic lives here; the templates only see ready-made values, flags and lists.
function model(c: Choices) {
  const adapters = ["inbound-http-jsonapi", c.kafka && "inbound-kafka", c.htmxHono && "inbound-http-json-vm"].filter(Boolean);
  return { ...c, adapters, interModule: ["core", ...adapters] };
}

const base = { groupId: "org.acme", artifactId: "shop", pkg: "org.acme.shop" };
const sets: Record<string, Choices> = {
  none: { ...base, kafka: false, htmxHono: false, validation: false },
  full: { ...base, kafka: true, htmxHono: true, validation: true },
};
const tpl = join(import.meta.dir, "templates");
for (const [name, c] of Object.entries(sets)) {
  const files: Record<string, string> = {
    "pom.xml": "pom.xml",
    "inbound-http-jsonapi/ExampleReceiver.java":
      `inbound-http-jsonapi/src/main/java/${c.pkg.replaceAll(".", "/")}/feature/example/ExampleReceiver.java`,
  };
  for (const [src, dst] of Object.entries(files)) {
    const out = Mustache.render(readFileSync(join(tpl, src), "utf8"), model(c));
    const target = join(import.meta.dir, "..", "out", "mustache-ts", name, dst);
    mkdirSync(dirname(target), { recursive: true });
    writeFileSync(target, out);
    console.log(`${name}: ${dst}`);
  }
}
