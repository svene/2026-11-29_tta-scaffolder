/*
 * The one place ui-hono names inbound-http-json-vm's sources: the templates, render(), the route table and the Page
 * table stay there, next to the Java view models and the spec, and are imported in place. Their types come from
 * api.d.ts, generated there from the spec by ./mvnw (generate-sources): build inbound-http-json-vm before ui-hono.
 */
export {routes} from "../../inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/app/routes";
export {pages} from "../../inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/app/pages";
export {languageName, offered, shownLanguage, t, translate, useCatalogs} from "../../inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/infra/i18n";
export {userLanguage, type UserLanguage} from "../../inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/infra/language";
export type {PlainCode} from "../../inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/infra/translator";
export {render} from "../../inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/infra/render";
export {withText} from "../../inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/infra/problem-text";
export type {PageEntry, PageRoute} from "../../inbound-http-json-vm/src/main/java/org/acme/shop/cross/htmlrender/infra/spec";
