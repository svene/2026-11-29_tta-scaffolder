import {registerHonoExtension} from "../infra/hx-hono";
import {routes} from "./routes";

/** The esbuild entry: registers the `hono` htmx extension with this app's routes. */
registerHonoExtension(routes);
