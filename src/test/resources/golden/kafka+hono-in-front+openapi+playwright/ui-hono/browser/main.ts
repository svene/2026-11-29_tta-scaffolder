import {registerErrorRules} from "./error-rules";
import {registerFormProblemsExtension} from "./form-problems";

/**
 * The browser bundle (esbuild entry, /assets/<version>/js/front.js): htmx's error rules and the form-problems
 * extension. It renders nothing: the Front server answers HTML, so there are no templates and no route table here;
 * error-rules adds problem details to an Action's Accept.
 */
registerErrorRules();
registerFormProblemsExtension();

// Fires every event the server pushes over /ui-events (cross.htmlrender.infra.UiEventsSSE, through the Front server's
// pass-through) on document.body, where components listen with hx-trigger="<event> from:body", just as for an
// HX-Trigger response header. EventSource reconnects by itself when the server restarts.
new EventSource("/ui-events").addEventListener("message", (e) =>
	document.body.dispatchEvent(new CustomEvent(e.data, {bubbles: true})));
