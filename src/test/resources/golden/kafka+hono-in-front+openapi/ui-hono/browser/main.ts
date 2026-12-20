import {registerErrorRules} from "./error-rules";
import {registerFormProblemsExtension} from "./form-problems";
import {registerUiEventsExtension} from "./hx-ui-events";

/**
 * The browser bundle (esbuild entry, /assets/<version>/js/front.js): htmx's error rules, the form-problems and the
 * ui-events extensions.
 * It renders nothing: the Front server answers HTML, so there are no templates and no route table here;
 * error-rules adds problem details to an Action's Accept.
 */
registerErrorRules();
registerFormProblemsExtension(() => "Request failed. Please try again.");
registerUiEventsExtension();
