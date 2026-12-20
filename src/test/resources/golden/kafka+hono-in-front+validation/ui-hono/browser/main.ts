import {registerErrorRules} from "./error-rules";
import {registerFormProblemsExtension} from "./form-problems";
import {registerUiEventsExtension} from "./hx-ui-events";

/**
 * The browser bundle (esbuild entry, /assets/<version>/js/front.js): htmx's error rules, the form-problems and the
 * ui-events extensions.
 * It renders nothing: the Front server answers HTML, so there are no templates, no route table and no
 * Accept rewrite here.
 */
registerErrorRules();
registerFormProblemsExtension(() => "Request failed. Please try again.");
registerUiEventsExtension();
