import {RouteDefinition} from "../infra/route-types";
import {nameUrl} from "./api";
import {UiRouteName} from "../generated/types/vm-types";
import {ExamplePage} from "../../../feature/example/example-page";
import {ExampleList} from "../../../feature/example/example-list";
import {ExampleForm} from "../../../feature/example/example-form";

/**
 * Every component route: the URL a template uses in `hx-get`, and the template that renders the route's view model.
 *
 * `satisfies Record<UiRouteName, RouteDefinition>` checks the keys against the Java UiRouteName enum (generated into
 * vm-types.d.ts), so a missing or misspelled route breaks `tsc --noEmit`.
 */
export const routes = {
	ExamplePage: {url: () => nameUrl("ExamplePage"), render: ExamplePage},
	ExampleList: {url: () => nameUrl("ExampleList"), render: ExampleList},
	ExampleForm: {url: () => nameUrl("ExampleForm"), render: ExampleForm},
} satisfies Record<UiRouteName, RouteDefinition>;
