import {registerErrorRules} from "./error-rules";
import {registerFormProblemsExtension} from "./form-problems";

/**
 * The browser bundle (esbuild entry, /assets/<version>/js/front.js): htmx's error rules and the form-problems
 * extension. It renders nothing: the Front server answers HTML, so there are no templates and no route table here;
 * error-rules adds problem details to an Action's Accept.
 */
registerErrorRules();
registerFormProblemsExtension();
