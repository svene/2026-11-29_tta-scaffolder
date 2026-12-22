import {registerErrorRules} from "./error-rules";
import {errorText} from "./error-texts";
import {registerFormProblemsExtension} from "./form-problems";
import {registerUiEventsExtension} from "./hx-ui-events";
import {registerLanguageSwitcher} from "./language-switcher";

/**
 * The browser bundle (esbuild entry, /assets/<version>/js/front.js): htmx's error rules, the form-problems and the
 * ui-events extensions, the language switcher.
 * It renders nothing: the Render server renders the HTML, so there are no templates, no route table and no
 * Accept rewrite here.
 */
registerErrorRules();
registerFormProblemsExtension(() => errorText("request"));
registerUiEventsExtension();
registerLanguageSwitcher();
