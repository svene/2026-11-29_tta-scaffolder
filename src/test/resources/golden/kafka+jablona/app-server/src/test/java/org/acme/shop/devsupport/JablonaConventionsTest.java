package org.acme.shop.devsupport;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.ArchConfiguration;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.acme.shop.cross.htmlrender.app.UiPage;
import org.acme.shop.cross.htmlrender.app.UiRouteName;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks the conventions of the Jablona UI that javac cannot: the templates of {@code inbound-http-json-vm} take every URL
 * and event name from the Java side and put no data into HTML unescaped; an Action's URL names a method there is; a
 * component's {@code /uiroute/} URL never lands in the address bar; the assets come from {@code ui-browser}.
 * <p>
 * The checks read the sources as text: an {@code hx-*} attribute is found in a template string, not in markup built some
 * other way. The class scan is set up as in {@code ArchitectureTest}: project JARs included, third-party classes only by
 * name.
 * <p>
 * Runs with app-server as the working directory, as surefire and IDEs do for a Maven module.
 */
class JablonaConventionsTest {
	private static final String PKG_ROOT = "org.acme.shop";
	private static final String PKG_ROOT_PATH = "/" + PKG_ROOT.replace('.', '/') + "/";

	/** The project root: the parent of app-server. */
	private static final Path ROOT = Path.of("").toAbsolutePath().getParent();
	private static final Path MODULE = ROOT.resolve("inbound-http-json-vm");
	private static final Path SOURCES = MODULE.resolve("src/main/java");
	private static final Path HTMLRENDER = SOURCES.resolve(PKG_ROOT.replace('.', '/') + "/cross/htmlrender");
	private static final Path UI = ROOT.resolve("ui-browser");
	private static final Path SHELL = HTMLRENDER.resolve("infra/Shell.jablona");

	/** An attribute value in a template: {@code ${...}} expressions (which may hold quotes) and plain text. */
	private static final String VALUE = "\"((?:\\$\\{[^}]*\\}|\\$(?!\\{)|[^\"$])*)\"";
	private static final Pattern MUTATION_ATTRIBUTE = Pattern.compile("hx-(post|put|patch|delete)\\s*=\\s*" + VALUE);
	private static final Pattern GET_ATTRIBUTE = Pattern.compile("hx-get\\s*=\\s*" + VALUE);
	private static final Pattern TRIGGER_ATTRIBUTE = Pattern.compile("hx-trigger\\s*=\\s*" + VALUE);
	private static final Pattern QUEUE_LAST = Pattern.compile("hx-sync\\s*=\\s*\"this:queue last\"");
	private static final Pattern PUSH_URL_ATTRIBUTE = Pattern.compile("hx-(?:push|replace)-url\\s*=\\s*" + VALUE);
	private static final Pattern ACTION_URL = Pattern.compile("\\s*\\$\\{actionUrl\\((\\w+)\\.class, \"(\\w+)\"[^}]*\\)}\\s*");
	private static final Pattern ROUTE_URL = Pattern.compile("\\s*\\$\\{UiRouteName\\.\\w+\\.url\\([^}]*\\)}\\s*");
	/** A start tag in a template; {@code ${...}} expressions may hold a {@code >}. */
	private static final Pattern TAG = Pattern.compile("<[a-zA-Z][\\w-]*\\b(?:\\$\\{[^}]*\\}|[^>])*>");
	private static final Pattern FORM_TAG = Pattern.compile("<form\\b(?:\\$\\{[^}]*\\}|[^>])*>");
	/** A form with its fields, up to its end tag. */
	private static final Pattern FORM = Pattern.compile("(?s)(<form\\b(?:\\$\\{[^}]*\\}|[^>])*>)(.*?)</form>");
	private static final Pattern FIELD_NAME = Pattern.compile("(?s)<(?:input|select|textarea)\\b[^>]*?\\sname\\s*=\\s*\"([^\"]*)\"");
	private static final Pattern NO_SWAP = Pattern.compile("hx-swap\\s*=\\s*\"none\"");
	private static final Pattern SCRIPT = Pattern.compile("<script\\b([^>]*)>");
	private static final Pattern STYLESHEET_HREF = Pattern.compile("<link\\b[^>]*\\bhref\\s*=\\s*\"([^\"]*)\"[^>]*>");
	private static final Pattern VENDORED_BULMA = Pattern.compile("\\$\\{assets\\}/(css/bulma/[^/]+/bulma(\\.min)?\\.css)");
	private static final Pattern EXECUTION = Pattern.compile("(?s)<execution>(.*?)</execution>");
	private static final Pattern PHASE = Pattern.compile("<phase>\\s*([\\w-]+)\\s*</phase>");

	private static final Set<String> HTTP_METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");
	private static final String HTML = "io.github.svene.jablona.Html";
	private static final String RESPONSE = "jakarta.ws.rs.core.Response";
	/** The Maven default lifecycle up to verify: typecheck bound to a later phase does not run in ./mvnw verify. */
	private static final List<String> PHASES_UP_TO_VERIFY = List.of("validate", "initialize", "generate-sources",
		"process-sources", "generate-resources", "process-resources", "compile", "process-classes",
		"generate-test-sources", "process-test-sources", "generate-test-resources", "process-test-resources",
		"test-compile", "process-test-classes", "test", "prepare-package", "package", "pre-integration-test",
		"integration-test", "post-integration-test", "verify");

	private static final ImportOption EXCLUDE_THIRD_PARTY_JARS =
		location -> !location.isJar() || location.contains(PKG_ROOT_PATH);

	static JavaClasses importedClasses;
	/** Every template of inbound-http-json-vm, without comments. */
	static Map<Path, String> templates;
	/** Every TypeScript file of the browser bundle, without comments. */
	static Map<Path, String> browser;

	@BeforeAll
	static void beforeAll() throws IOException {
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForMemberTypes", "0");
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForAccessToTypes", "0");
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForSupertypes", "0");
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForEnclosingTypes", "0");
		ArchConfiguration.get().setProperty("import.dependencyResolutionProcess.maxIterationsForGenericSignatureTypes", "0");

		importedClasses = new ClassFileImporter(List.of(
			ImportOption.Predefined.DO_NOT_INCLUDE_TESTS,
			EXCLUDE_THIRD_PARTY_JARS,
			new ExcludeExternalSurrogates()
		)).importPackages(PKG_ROOT);

		assertTrue(Files.isDirectory(HTMLRENDER), "no " + HTMLRENDER + "; run from app-server");
		templates = filesIn(SOURCES, ".jablona");
		browser = filesIn(UI.resolve("browser"), ".ts");
		assertTrue(templates.containsKey(SHELL), "no " + SHELL);
	}

	/**
	 * raw() and new Html(...) put a value into the HTML as it is, wherever it stands, so data in it is an injection. No
	 * template needs them. Read from the compiled classes, so a helper class next to the templates counts too.
	 */
	@Test
	void no_raw_html() {
		List<String> problems = accessesToHtml(Set.of("raw", "<init>")).toList();
		assertTrue(problems.isEmpty(), "raw() on data that may come from a view model; let html`...` escape it: "
			+ problems);
	}

	/** The text of a template inserted into another one is escaped a second time. Insert the Html itself. */
	@Test
	void only_the_filter_takes_the_text_of_a_template() {
		List<String> problems = accessesToHtml(Set.of("value", "toString"))
			.filter(access -> !access.contains(".HtmlRenderFilter."))
			.toList();
		assertTrue(problems.isEmpty(), "value() or toString() on a template's Html outside HtmlRenderFilter; return the"
			+ " Html: " + problems);
	}

	/** Page URLs and route names come from UiPage and UiRouteName: one written elsewhere drifts from them unnoticed. */
	@Test
	void page_and_route_urls_are_written_only_in_their_enums() {
		Set<String> urls = new HashSet<>();
		Set<String> names = new HashSet<>();
		for (UiPage page : UiPage.values()) {
			urls.add(page.path());
			names.add(page.name());
		}
		for (UiRouteName route : UiRouteName.values()) {
			urls.add(route.url());
			names.add(route.name());
		}
		List<String> problems = new ArrayList<>();
		templates.forEach((file, text) -> problems.addAll(quoted(urls, file, text)));
		browser.forEach((file, text) -> {
			problems.addAll(quoted(urls, file, text));
			problems.addAll(quoted(names, file, text));
		});
		assertTrue(problems.isEmpty(), "Page URLs or route names written out; in a template take UiPage.X.path() or"
			+ " UiRouteName.X.url(), in ui-browser read them from the page: " + problems);
	}

	/**
	 * An Action's URL comes from the {@code @Path}s of its Receiver, by the method's name, a string to javac: there must
	 * be such a method, and the attribute's verb must be its HTTP method, or the request ends in a 405.
	 */
	@Test
	void mutations_name_a_java_method_and_its_verb() {
		List<String> problems = new ArrayList<>();
		templates.forEach((file, text) -> MUTATION_ATTRIBUTE.matcher(text).results().forEach(match -> {
			String where = match.group() + " in " + ROOT.relativize(file);
			Matcher call = ACTION_URL.matcher(match.group(2));
			if (!call.matches()) {
				problems.add(where + " (use actionUrl(XActionReceiver.class, \"method\", ...))");
				return;
			}
			List<String> verbs = importedClasses.stream().filter(javaClass -> javaClass.getSimpleName().equals(call.group(1)))
				.flatMap(javaClass -> javaClass.getMethods().stream())
				.filter(method -> method.getName().equals(call.group(2)))
				.flatMap(method -> httpMethod(method).stream()).toList();
			if (!verbs.equals(List.of(match.group(1).toUpperCase()))) problems.add(where + ", but the method's verb is " + verbs);
		}));
		assertTrue(problems.isEmpty(), "mutation attributes that no Java method answers: " + problems);
	}

	/**
	 * A form sends its fields by name: one that is no {@code @FormParam} of its Action is lost, and a parameter without a
	 * field is always null. A form's fields stand in the form's own template.
	 */
	@Test
	void form_fields_are_the_parameters_of_their_action() {
		List<String> problems = new ArrayList<>();
		templates.forEach((file, text) -> FORM.matcher(text).results().forEach(form -> {
			Matcher mutation = MUTATION_ATTRIBUTE.matcher(form.group(1));
			if (!mutation.find()) return;
			Matcher call = ACTION_URL.matcher(mutation.group(2));
			if (!call.matches()) return; // mutations_name_a_java_method_and_its_verb reports it
			Set<String> fields = new TreeSet<>();
			FIELD_NAME.matcher(form.group(2)).results().forEach(field -> fields.add(field.group(1)));
			Set<String> parameters = new TreeSet<>();
			importedClasses.stream().filter(javaClass -> javaClass.getSimpleName().equals(call.group(1)))
				.flatMap(javaClass -> javaClass.getMethods().stream())
				.filter(method -> method.getName().equals(call.group(2)))
				.flatMap(method -> method.getParameterAnnotations().stream()).flatMap(Set::stream)
				.filter(annotation -> annotation.getRawType().getName().equals("jakarta.ws.rs.FormParam"))
				.forEach(annotation -> parameters.add(String.valueOf(annotation.get("value").orElse(""))));
			if (!fields.equals(parameters)) {
				problems.add(ROOT.relativize(file) + " has the fields " + fields + ", but " + call.group(1) + "." + call.group(2) + " takes " + parameters);
			}
		}));
		assertTrue(problems.isEmpty(), "forms whose fields are not their Action's form parameters: " + problems);
	}

	/**
	 * A component's {@code /uiroute/} URL is no page: pushed into the address bar, a reload or a link opened in a new tab
	 * would show a bare fragment. Only Page URLs are pushed; a component swap leaves the history alone.
	 */
	@Test
	void component_urls_are_never_pushed() {
		List<String> problems = new ArrayList<>();
		templates.forEach((file, text) -> TAG.matcher(text).results().map(match -> match.group()).forEach(tag -> {
			Matcher push = PUSH_URL_ATTRIBUTE.matcher(tag);
			if (!push.find() || push.group(1).strip().equals("false")) return;
			Matcher get = GET_ATTRIBUTE.matcher(tag);
			boolean componentUrl = get.find() && (ROUTE_URL.matcher(get.group(1)).matches() || get.group(1).contains("/uiroute/"));
			if (componentUrl || push.group(1).contains("/uiroute/") || ROUTE_URL.matcher(push.group(1)).matches()) {
				problems.add(tag + " in " + ROOT.relativize(file));
			}
		}));
		assertTrue(problems.isEmpty(), "elements that push a /uiroute/ URL into the history; push a Page URL from the"
			+ " Page table, or drop hx-push-url: " + problems);
	}

	/** The browser reads the status and headers: 204 with HX-Trigger on success, 400 problem details on invalid input. */
	@Test
	void action_receivers_answer_with_a_response() {
		List<String> problems = importedClasses.stream()
			.filter(javaClass -> javaClass.getSimpleName().endsWith("ActionReceiver"))
			.flatMap(javaClass -> javaClass.getMethods().stream())
			.filter(method -> httpMethod(method).isPresent())
			.filter(method -> !method.getRawReturnType().getName().equals(RESPONSE))
			.map(method -> method.getFullName() + " returns " + method.getRawReturnType().getName())
			.toList();
		assertTrue(problems.isEmpty(), "*ActionReceiver methods that do not return a jakarta.ws.rs.core.Response (204 +"
			+ " HX-Trigger on success, 400 problem details from ProblemResponse on invalid input): " + problems);
	}

	/** Route URLs and event names from the enums do not compile any more when these change. */
	@Test
	void route_urls_and_event_names_come_from_the_enums() {
		List<String> events = importedClasses.stream()
			.filter(javaClass -> javaClass.getName().equals(PKG_ROOT + ".cross.htmlrender.app.UiEventName"))
			.flatMap(javaClass -> javaClass.getEnumConstants().stream())
			.map(constant -> constant.name())
			.toList();
		List<String> problems = new ArrayList<>();
		templates.forEach((file, text) -> {
			GET_ATTRIBUTE.matcher(text).results()
				.filter(match -> !ROUTE_URL.matcher(match.group(1)).matches())
				.forEach(match -> problems.add(match.group() + " in " + ROOT.relativize(file) + " (use UiRouteName.X.url())"));
			TRIGGER_ATTRIBUTE.matcher(text).results()
				.filter(match -> Stream.of(match.group(1).replaceAll("\\$\\{[^}]*\\}", " ").split("[^\\w]+"))
					.anyMatch(events::contains))
				.forEach(match -> problems.add(match.group() + " in " + ROOT.relativize(file) + " (use ${X} of UiEventName)"));
		});
		assertTrue(problems.isEmpty(), "literal route URLs or event names in templates: "
			+ problems);
	}

	/**
	 * A 4xx or 5xx is neither swapped nor pushed: the error rules show the banner (or, for a 401, load the page), and a
	 * form's problem details go to form-problems.
	 */
	@Test
	void errors_are_not_swapped_and_show_the_error_banner() {
		Path rules = UI.resolve("browser/error-rules.ts");
		String code = withoutComments(read(rules));
		List<String> problems = new ArrayList<>();
		if (!Pattern.compile("noSwap\\s*=[^;]*[\"']4xx[\"'][^;]*[\"']5xx[\"']").matcher(code).find()) {
			problems.add(ROOT.relativize(rules) + " no longer adds \"4xx\" and \"5xx\" to htmx.config.noSwap");
		}
		if (!Pattern.compile("\\.push\\s*=\\s*[\"']false[\"']").matcher(code).find()) {
			problems.add(ROOT.relativize(rules) + " no longer clears the push of a failed request");
		}
		if (!Pattern.compile("\\bid\\s*=\\s*\"error-banner\"").matcher(read(SHELL)).find()) {
			problems.add(ROOT.relativize(SHELL) + " has no element with id=\"error-banner\"");
		}
		String main = withoutComments(read(UI.resolve("browser/main.ts")));
		if (!main.contains("registerErrorRules(")) problems.add("ui-browser/browser/main.ts no longer registers the error rules");
		assertTrue(problems.isEmpty(), "errors would be swapped into the page, pushed, or not shown: " + problems);
	}

	/**
	 * A form's problem details are shown on its fields by the form-problems extension, not swapped: the form keeps what
	 * was typed. So a form swaps nothing ({@code hx-swap="none"}), has a {@code [data-form-problems]} element for the
	 * text that belongs to no field, and has no {@code hx-status}.
	 */
	@Test
	void forms_leave_problem_details_to_the_form_problems_extension() {
		List<String> problems = new ArrayList<>();
		templates.forEach((file, text) -> FORM_TAG.matcher(text).results().forEach(match -> {
			String tag = match.group();
			String where = " in " + ROOT.relativize(file);
			if (tag.contains("hx-status")) problems.add(tag + where + " has hx-status");
			if (!NO_SWAP.matcher(tag).find()) problems.add(tag + where + " lacks hx-swap=\"none\"");
			if (!text.contains("data-form-problems")) problems.add(tag + where + ": the file has no [data-form-problems]");
		}));
		String main = withoutComments(read(UI.resolve("browser/main.ts")));
		if (!main.contains("registerFormProblemsExtension(")) problems.add("ui-browser/browser/main.ts no longer registers form-problems");
		assertTrue(problems.isEmpty(), "forms whose problem details would be swapped or not shown: " + problems);
	}

	/** Bulma is vendored under the versioned asset path like htmx: no CDN at runtime. Another CSS framework is fine. */
	@Test
	void bulma_is_vendored() {
		List<String> problems = new ArrayList<>();
		STYLESHEET_HREF.matcher(read(SHELL)).results().map(match -> match.group(1))
			.filter(href -> href.toLowerCase().contains("bulma"))
			.forEach(href -> {
				Matcher vendored = VENDORED_BULMA.matcher(href);
				if (!vendored.matches()) {
					problems.add(href + " is not the vendored ${assets}/css/bulma/<version>/bulma.min.css");
				} else if (!Files.isRegularFile(UI.resolve("static").resolve(vendored.group(1)))) {
					problems.add(href + " is not in " + ROOT.relativize(UI.resolve("static")));
				}
			});
		assertTrue(problems.isEmpty(), ROOT.relativize(SHELL) + " loads Bulma from elsewhere: " + problems);
	}

	/**
	 * A component that fetches again on a UI event ({@code hx-trigger} with {@code from:body}) carries
	 * {@code hx-sync="this:queue last"}. htmx's default, {@code queue first}, sends the values of an older event when a
	 * request waits; {@code drop} loses events; {@code replace} shows nothing under a steady stream. A refetch lost
	 * this way showed only in a browser, as a stale list until the next event.
	 */
	@Test
	void refetches_on_ui_events_queue_the_last_fetch() {
		List<String> problems = new ArrayList<>();
		templates.forEach((file, text) -> TAG.matcher(text).results().map(match -> match.group()).forEach(tag -> {
			if (TRIGGER_ATTRIBUTE.matcher(tag).results().anyMatch(trigger -> trigger.group(1).contains("from:body")) && !QUEUE_LAST.matcher(tag).find()) {
				problems.add(ROOT.relativize(file) + ": " + tag.replaceAll("\\s+", " "));
			}
		}));
		assertTrue(problems.isEmpty(), "refetches on a UI event without hx-sync=\"this:queue last\": " + problems);
	}

	/**
	 * A component that catches up on {@code ChannelOpened} swaps with {@code outerMorph}, not {@code outerHTML}.
	 * {@code outerHTML} removes the element with the first answer, and with it the refetch that waits in its
	 * {@code hx-sync="this:queue last"} queue: the list stays stale until the next event. A morph keeps the element.
	 * A form does not list {@code ChannelOpened} (a refetch would wipe what was typed), so it may swap with outerHTML.
	 */
	@Test
	void components_that_catch_up_morph_their_swap() {
		Pattern outerHtml = Pattern.compile("hx-swap\\s*=\\s*\"outerHTML\"");
		List<String> problems = new ArrayList<>();
		templates.forEach((file, text) -> TAG.matcher(text).results().map(match -> match.group()).forEach(tag -> {
			if (TRIGGER_ATTRIBUTE.matcher(tag).results().anyMatch(trigger -> trigger.group(1).contains("ChannelOpened")) && outerHtml.matcher(tag).find()) {
				problems.add(ROOT.relativize(file) + ": " + tag.replaceAll("\\s+", " "));
			}
		}));
		assertTrue(problems.isEmpty(), "lists ChannelOpened but swaps with outerHTML, which drops the refetch waiting in the"
			+ " hx-sync queue; use hx-swap=\"outerMorph\": " + problems);
	}

	/** The shell opens the push channel once, outside every swap target, with hx-sse loaded after htmx and before the bundle. */
	@Test
	void shell_opens_the_push_channel_once() {
		String html = read(SHELL);
		List<String> scripts = SCRIPT.matcher(html).results().map(match -> match.group(1)).toList();
		int htmx = indexOf(scripts, "/js/htmx/4.0.2/htmx.js");
		int sse = indexOf(scripts, "/ext/hx-sse.js");
		int bundle = indexOf(scripts, "/js/front.js");
		List<String> problems = new ArrayList<>();
		if (!Pattern.compile("hx-sse:connect\\s*=\\s*\"/ui-events\"[^>]*\\bhx-ui-events\\b").matcher(html).find()) {
			problems.add("no element with hx-sse:connect=\"/ui-events\" and hx-ui-events");
		}
		Matcher channel = Pattern.compile("<[a-z]+\\b[^>]*hx-sse:connect\\s*=\\s*\"/ui-events\"[^>]*>").matcher(html);
		if (channel.find() && !(channel.group().matches("(?s).*\\sid\\s*=\\s*\"[^\"]+\".*")
			&& channel.group().matches("(?s).*\\shx-preserve\\b.*"))) {
			problems.add("the channel element needs an id and hx-preserve, or a boosted click or a history restore"
				+ " closes its stream and opens a new one");
		}
		if (sse < 0 || sse < htmx || sse > bundle) problems.add("hx-sse.js must load after htmx.js and before the bundle");
		assertTrue(problems.isEmpty(), ROOT.relativize(SHELL) + ": " + problems);
	}

	/** The extensions register at parse time, so htmx must be there first and neither may wait for the page. */
	@Test
	void htmx_loads_before_the_bundle_and_neither_waits() {
		List<String> scripts = SCRIPT.matcher(read(SHELL)).results().map(match -> match.group(1)).toList();
		int htmx = indexOf(scripts, "/js/htmx/");
		int bundle = indexOf(scripts, "/js/front.js");
		List<String> problems = new ArrayList<>();
		if (htmx < 0) problems.add("no <script> for ${assets}/js/htmx/<version>/htmx.js");
		if (bundle < 0) problems.add("no <script> for ${assets}/js/front.js");
		if (htmx >= 0 && bundle >= 0 && bundle < htmx) problems.add("the bundle loads before htmx");
		for (int i : new int[] {htmx, bundle}) {
			if (i >= 0 && Pattern.compile("\\b(defer|async)\\b|type\\s*=\\s*\"module\"").matcher(scripts.get(i)).find()) {
				problems.add("<script" + scripts.get(i) + "> is deferred, async or a module");
			}
		}
		assertTrue(problems.isEmpty(), ROOT.relativize(SHELL) + ": load htmx, then the bundle, both plain <script src>:"
			+ " " + problems);
	}

	/**
	 * The assets come from ui-browser's build, which app-server packages: a copy in the sources would drift. An index.html
	 * would take / from the default page.
	 */
	@Test
	void quarkus_serves_no_page_or_asset() {
		List<String> problems = Stream.of("app-server", "inbound-http-json-vm")
			.map(module -> ROOT.resolve(module).resolve("src/main/resources/META-INF/resources"))
			.flatMap(web -> Stream.of("index.html", "js/htmx", "js/hono", "css/bulma").map(web::resolve))
			.filter(Files::exists)
			.map(path -> ROOT.relativize(path).toString())
			.toList();
		assertTrue(problems.isEmpty(), "Quarkus serves pages or assets that belong to ui-browser; delete them: "
			+ problems);
	}

	/** Dev reload sends the application requests and answers one of its own: it must not exist in a test or production build. */
	@Test
	void dev_reload_beans_are_dev_only() {
		List<String> problems = importedClasses.stream()
			.filter(javaClass -> javaClass.getPackageName().equals(PKG_ROOT + ".cross.devreload"))
			.filter(javaClass -> javaClass.isTopLevelClass())
			.filter(javaClass -> javaClass.getAnnotations().stream().noneMatch(annotation ->
				annotation.getRawType().getName().equals("io.quarkus.arc.profile.IfBuildProfile")
					&& "dev".equals(annotation.get("value").orElse(null))))
			.map(javaClass -> javaClass.getName())
			.toList();
		assertTrue(problems.isEmpty(), "cross.devreload classes without @IfBuildProfile(\"dev\"): " + problems);
	}

	/** esbuild strips the types of the browser bundle unchecked: only tsc --noEmit checks them. */
	@Test
	void typecheck_runs_in_verify() {
		Path pom = UI.resolve("pom.xml");
		List<String> typecheck = EXECUTION.matcher(read(pom).replaceAll("(?s)<!--.*?-->", "")).results()
			.map(match -> match.group(1))
			.filter(execution -> execution.contains("<arguments>run typecheck</arguments>"))
			.toList();
		assertTrue(!typecheck.isEmpty(), ROOT.relativize(pom) + " has no execution running `npm run typecheck`;"
			+ " restore the typecheck execution of frontend-maven-plugin");
		for (String execution : typecheck) {
			Matcher phase = PHASE.matcher(execution);
			assertTrue(!phase.find() || PHASES_UP_TO_VERIFY.contains(phase.group(1)), ROOT.relativize(pom)
				+ " binds typecheck to phase " + phase.group(1) + ", after verify");
		}
		assertTrue(Pattern.compile("\"typecheck\"\\s*:\\s*\"tsc --noEmit\"").matcher(read(UI.resolve("package.json"))).find(),
			ROOT.relativize(UI.resolve("package.json")) + " lost its script \"typecheck\": \"tsc --noEmit\"; restore it");
	}

	/** The Node install, the npm packages and the build of ui-browser are rebuilt by every ./mvnw verify. */
	@Test
	void build_output_is_git_ignored() {
		List<String> lines = read(ROOT.resolve(".gitignore")).lines().map(String::strip)
			.filter(line -> !line.startsWith("#")).toList();
		List<String> problems = new ArrayList<>();
		if (lines.stream().noneMatch(line -> line.endsWith("ui-browser/node/"))) problems.add("/ui-browser/node/");
		if (lines.stream().noneMatch(line -> line.endsWith("ui-browser/dist/"))) problems.add("/ui-browser/dist/");
		if (lines.stream().noneMatch(line -> line.startsWith("node_modules") || line.contains("/node_modules"))) problems.add("node_modules/");
		assertTrue(problems.isEmpty(), ".gitignore does not ignore build output; add: " + problems);
	}

	@Test
	void jablona_guides_stay_linked_from_the_architecture_section() {
		Matcher section = Pattern.compile("(?ms)^## Architecture$(.*?)(?=^## |\\z)").matcher(read(ROOT.resolve("README.md")));
		assertTrue(section.find() && section.group(1).contains("/docs/techniques/jablona/README.md)")
				&& section.group(1).contains("/docs/techniques/jablona/quarkus.md)"),
			"README.md's ## Architecture section no longer links the Jablona Technique and its Quarkus page;"
				+ " restore the links");
	}

	/** Where the project's classes call or reference one of these methods of Jablona's Html. */
	private static Stream<String> accessesToHtml(Set<String> methods) {
		return importedClasses.stream()
			.flatMap(javaClass -> javaClass.getAccessesFromSelf().stream())
			.filter(access -> access.getTargetOwner().getName().equals(HTML) && methods.contains(access.getTarget().getName()))
			.map(access -> access.getDescription());
	}

	/** The words that stand in {@code text} as a whole string or attribute value, a URL also with a query behind it. */
	private static List<String> quoted(Set<String> words, Path file, String text) {
		return words.stream()
			.filter(word -> Pattern.compile("[\"'`]" + Pattern.quote(word) + "[\"'`?]").matcher(text).find())
			.map(word -> word + " in " + ROOT.relativize(file))
			.toList();
	}

	private static Map<Path, String> filesIn(Path dir, String extension) throws IOException {
		Map<Path, String> files = new HashMap<>();
		try (Stream<Path> paths = Files.walk(dir)) {
			for (Path file : paths.filter(f -> f.toString().endsWith(extension)).toList()) {
				files.put(file, withoutComments(Files.readString(file)));
			}
		}
		return files;
	}

	private static Optional<String> httpMethod(JavaMethod method) {
		return method.getAnnotations().stream()
			.map(annotation -> annotation.getRawType().getName())
			.filter(name -> name.startsWith("jakarta.ws.rs.") && HTTP_METHODS.contains(name.substring("jakarta.ws.rs.".length())))
			.map(name -> name.substring("jakarta.ws.rs.".length()))
			.findFirst();
	}

	private static int indexOf(List<String> scripts, String src) {
		for (int i = 0; i < scripts.size(); i++) {
			if (scripts.get(i).contains(src)) return i;
		}
		return -1;
	}

	/** Block comments and whole-line {@code //} comments: their examples are not code. */
	private static String withoutComments(String text) {
		return text.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)^\\s*//.*$", "");
	}

	private static String read(Path file) {
		assertTrue(Files.isRegularFile(file), ROOT.relativize(file) + " is missing");
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
