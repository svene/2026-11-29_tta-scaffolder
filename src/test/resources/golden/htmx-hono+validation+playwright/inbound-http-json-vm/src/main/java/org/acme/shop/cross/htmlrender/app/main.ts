import {registerFormProblemsExtension} from "../infra/form-problems";
import {registerHonoExtension} from "../infra/hx-hono";
import {registerUiEventsExtension} from "../infra/hx-ui-events";
import {routes} from "./routes";

/**
 * The esbuild entry: registers the `hono` htmx extension with this app's routes, then `form-problems`, which shows a
 * form's problem details on its fields once `hono` has stopped their swap, and `ui-events`, which turns the push
 * channel's messages (hx-sse) into UI events on the body.
 */
registerHonoExtension(routes);
registerFormProblemsExtension();
registerUiEventsExtension();
