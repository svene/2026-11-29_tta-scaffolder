package org.acme.shop.devsupport;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.ArchConfiguration;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.github.svene.jablona.translator.TemplateFile;
import io.github.svene.jablona.translator.TemplateFile.Attribute;
import io.github.svene.jablona.translator.TemplateFile.Element;
import io.github.svene.jablona.translator.TemplateFile.Literal;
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
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks the conventions of the Jablona UI that javac cannot: the templates of {@code inbound-http-json-vm} take every URL
 * and event name from the Java side and put no data into HTML unescaped; an Action's URL names a method there is; a
 * component's {@code /uiroute/} URL never lands in the address bar; the shell loads the scripts in an order that works.
 * <p>
 * {@link TemplateFile} reads the tags and attributes, as the build does: an {@code hx-*} attribute is found where a
 * template writes it, not where {@code attr(...)} or {@code attrs(...)} adds it. The class scan is set up as in {@code ArchitectureTest}: project JARs included, third-party classes only by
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
	private static final Path ASSETS = MODULE.resolve("src/main/resources/META-INF/resources/assets");
	private static final Path SHELL = HTMLRENDER.resolve("infra/Shell.jablona");

	private static final Set<String> MUTATIONS = Set.of("hx-post", "hx-put", "hx-patch", "hx-delete");
	/** The Java of a <code>${...}</code> in an attribute's value. */
	private static final Pattern ACTION_URL = Pattern.compile("(?s)actionUrl\\((\\w+)\\.class,\\s*\"(\\w+)\".*\\)");
	private static final Pattern ROUTE_URL = Pattern.compile("(?s)UiRouteName\\.\\w+\\.url\\(.*\\)");
	private static final Pattern VENDORED_BULMA = Pattern.compile("assets\\.url\\(\"(css/bulma/[^/]+/bulma(\\.min)?\\.css)\"\\)");

	private static final Set<String> HTTP_METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");
	private static final String HTML = "io.github.svene.jablona.Html";

	private static final ImportOption EXCLUDE_THIRD_PARTY_JARS =
		location -> !location.isJar() || location.contains(PKG_ROOT_PATH);

	static JavaClasses importedClasses;
	/** The text of every template file of inbound-http-json-vm, its Java included, without comments. */
	static Map<Path, String> templateTexts;
	/** The elements of the same files. */
	static Map<Path, TemplateFile> templates;
	/** The project's own scripts, without comments; htmx is not among them. */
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
		templateTexts = filesIn(SOURCES, ".jablona");
		templates = new HashMap<>();
		for (Path file : templateTexts.keySet()) templates.put(file, TemplateFile.parse(Files.readString(file)));
		browser = filesIn(ASSETS.resolve("js"), ".js");
		browser.keySet().removeIf(file -> file.startsWith(ASSETS.resolve("js/htmx")));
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
		templateTexts.forEach((file, text) -> problems.addAll(quoted(urls, file, text)));
		browser.forEach((file, text) -> {
			problems.addAll(quoted(urls, file, text));
			problems.addAll(quoted(names, file, text));
		});
		assertTrue(problems.isEmpty(), "Page URLs or route names written out; in a template take UiPage.X.path() or"
			+ " UiRouteName.X.url(), in a script read them from the page: " + problems);
	}

	/**
	 * An Action's URL comes from the {@code @Path}s of its Contract, by the method's name, a string to javac: there must
	 * be such a method, and the attribute's verb must be its HTTP method, or the request ends in a 405. The Receiver has
	 * no annotations, so naming it instead of its Contract fails here too.
	 */
	@Test
	void mutations_name_a_java_method_and_its_verb() {
		List<String> problems = new ArrayList<>();
		eachElement((file, element) -> attributes(element, MUTATIONS).forEach(mutation -> {
			String where = shown(mutation) + " in " + place(file, element);
			Matcher call = ACTION_URL.matcher(onlyExpression(mutation));
			if (!call.matches()) {
				problems.add(where + " (use actionUrl(XActionContract.class, \"method\", ...))");
				return;
			}
			List<String> verbs = importedClasses.stream().filter(javaClass -> javaClass.getSimpleName().equals(call.group(1)))
				.flatMap(javaClass -> javaClass.getMethods().stream())
				.filter(method -> method.getName().equals(call.group(2)))
				.flatMap(method -> httpMethod(method).stream()).toList();
			if (!verbs.equals(List.of(mutation.name().substring("hx-".length()).toUpperCase()))) problems.add(where + ", but the method's verb is " + verbs);
		}));
		assertTrue(problems.isEmpty(), "mutation attributes that no Java method answers: " + problems);
	}

	/**
	 * {@code actionUrl} reads the Contract by reflection. A native image keeps a Contract's methods only if they are
	 * registered; without that every page with the form fails there, while the JVM build works.
	 */
	@Test
	void contracts_named_in_action_urls_are_registered_for_reflection() {
		Set<String> registered = new HashSet<>();
		importedClasses.stream().flatMap(javaClass -> javaClass.getAnnotations().stream())
			.filter(annotation -> annotation.getRawType().getName().equals("io.quarkus.runtime.annotations.RegisterForReflection"))
			.flatMap(annotation -> Stream.of((JavaClass[]) annotation.get("targets").orElse(new JavaClass[0])))
			.forEach(target -> registered.add(target.getSimpleName()));
		Set<String> problems = new TreeSet<>();
		eachElement((file, element) -> attributes(element, MUTATIONS).forEach(mutation -> {
			Matcher call = ACTION_URL.matcher(onlyExpression(mutation));
			if (call.matches() && !registered.contains(call.group(1))) {
				problems.add(call.group(1) + " in " + place(file, element));
			}
		}));
		assertTrue(problems.isEmpty(), "Contracts that a native image cannot read; put @RegisterForReflection(targets ="
			+ " XActionContract.class) on the Receiver: " + problems);
	}

	/**
	 * A form sends its fields by name: one that is no {@code @FormParam} of its Action is lost, and a parameter without a
	 * field is always null. A form's fields stand in the form's own template,
	 * not in another one it calls.
	 */
	@Test
	void form_fields_are_the_parameters_of_their_action() {
		List<String> problems = new ArrayList<>();
		eachElement("form", (file, form) -> attributes(form, MUTATIONS).forEach(mutation -> {
			Matcher call = ACTION_URL.matcher(onlyExpression(mutation));
			if (!call.matches()) return; // mutations_name_a_java_method_and_its_verb reports it
			Set<String> fields = new TreeSet<>();
			form.descendants().filter(element -> Set.of("input", "select", "textarea").contains(element.name()))
				.flatMap(field -> attributes(field, Set.of("name"))).forEach(name -> fields.add(name.text()));
			Set<String> parameters = new TreeSet<>();
			importedClasses.stream().filter(javaClass -> javaClass.getSimpleName().equals(call.group(1)))
				.flatMap(javaClass -> javaClass.getMethods().stream())
				.filter(method -> method.getName().equals(call.group(2)))
				.flatMap(method -> method.getParameterAnnotations().stream()).flatMap(Set::stream)
				.filter(annotation -> annotation.getRawType().getName().equals("jakarta.ws.rs.FormParam"))
				.forEach(annotation -> parameters.add(String.valueOf(annotation.get("value").orElse(""))));
			if (!fields.equals(parameters)) {
				problems.add(place(file, form) + " has the fields " + fields + ", but " + call.group(1) + "." + call.group(2) + " takes " + parameters);
			}
		}));
		assertTrue(problems.isEmpty(), "forms whose fields are not their Action's form parameters: " + problems);
	}

	/** An envelope that does not render itself is a 500 for a browser, though its JSON is right. */
	@Test
	void every_envelope_brings_its_template() {
		List<String> problems = new ArrayList<>();
		Map.of("Envelope", "UiEnvelope", "UiPage", "UiPageEnvelope").forEach((suffix, type) -> importedClasses.stream()
			.filter(javaClass -> javaClass.isRecord() && javaClass.getSimpleName().endsWith(suffix))
			.filter(javaClass -> !javaClass.isAssignableTo(PKG_ROOT + ".cross.htmlrender.infra." + type))
			.forEach(javaClass -> problems.add(javaClass.getSimpleName() + " does not implement " + type)));
		assertTrue(problems.isEmpty(), "records the Receivers answer that HtmlRenderer cannot make HTML of: " + problems);
	}

	/**
	 * A component's {@code /uiroute/} URL is no page: pushed into the address bar, a reload or a link opened in a new tab
	 * would show a bare fragment. Only Page URLs are pushed; a component swap leaves the history alone.
	 */
	@Test
	void component_urls_are_never_pushed() {
		List<String> problems = new ArrayList<>();
		eachElement((file, element) -> {
			boolean componentUrl = attributes(element, Set.of("hx-get")).anyMatch(JablonaConventionsTest::isRouteUrl);
			attributes(element, Set.of("hx-push-url", "hx-replace-url"))
				.filter(push -> !push.text().strip().equals("false"))
				.filter(push -> componentUrl || isRouteUrl(push))
				.forEach(push -> problems.add(element.source() + " in " + place(file, element)));
		});
		assertTrue(problems.isEmpty(), "elements that push a /uiroute/ URL into the history; push a Page URL from the"
			+ " Page table, or drop hx-push-url: " + problems);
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
		eachElement((file, element) -> {
			attributes(element, Set.of("hx-get"))
				.filter(get -> !ROUTE_URL.matcher(onlyExpression(get)).matches())
				.forEach(get -> problems.add(shown(get) + " in " + place(file, element) + " (use UiRouteName.X.url())"));
			attributes(element, Set.of("hx-trigger"))
				.filter(trigger -> trigger.value().stream()
					.flatMap(part -> part instanceof Literal(String text) ? Stream.of(text.split("\\W+")) : Stream.empty())
					.anyMatch(events::contains))
				.forEach(trigger -> problems.add(shown(trigger) + " in " + place(file, element) + " (use ${X} of UiEventName)"));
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
		Path rules = ASSETS.resolve("js/error-rules.js");
		String code = withoutComments(read(rules));
		List<String> problems = new ArrayList<>();
		if (!Pattern.compile("noSwap\\s*=[^;]*[\"']4xx[\"'][^;]*[\"']5xx[\"']").matcher(code).find()) {
			problems.add(ROOT.relativize(rules) + " no longer adds \"4xx\" and \"5xx\" to htmx.config.noSwap");
		}
		if (!Pattern.compile("\\.push\\s*=\\s*[\"']false[\"']").matcher(code).find()) {
			problems.add(ROOT.relativize(rules) + " no longer clears the push of a failed request");
		}
		if (templates.get(SHELL).elements().noneMatch(element -> has(element, "id", "error-banner"))) {
			problems.add(ROOT.relativize(SHELL) + " has no element with id=\"error-banner\"");
		}
		if (indexOf(shellScripts(), "js/error-rules.js") < 0) problems.add(ROOT.relativize(SHELL) + " no longer loads error-rules.js");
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
		eachElement("form", (file, form) -> {
			String where = form.source() + " in " + place(file, form);
			if (form.attributes().stream().anyMatch(attribute -> attribute.name().startsWith("hx-status"))) problems.add(where + " has hx-status");
			if (!has(form, "hx-swap", "none")) problems.add(where + " lacks hx-swap=\"none\"");
			if (templates.get(file).elements().noneMatch(element -> element.attribute("data-form-problems").isPresent())) {
				problems.add(where + ": the file has no [data-form-problems]");
			}
		});
		if (indexOf(shellScripts(), "js/form-problems.js") < 0) problems.add(ROOT.relativize(SHELL) + " no longer loads form-problems.js");
		assertTrue(problems.isEmpty(), "forms whose problem details would be swapped or not shown: " + problems);
	}

	/** Bulma is vendored in the project's assets like htmx: no CDN at runtime. Another CSS framework is fine. */
	@Test
	void bulma_is_vendored() {
		List<String> problems = new ArrayList<>();
		templates.get(SHELL).elements("link").flatMap(link -> attributes(link, Set.of("href")))
			.filter(href -> href.text().toLowerCase().contains("bulma"))
			.forEach(href -> {
				Matcher vendored = VENDORED_BULMA.matcher(onlyExpression(href));
				if (!vendored.matches()) {
					problems.add(href.text() + " is not the vendored ${assets.url(\"css/bulma/<version>/bulma.min.css\")}");
				} else if (!Files.isRegularFile(ASSETS.resolve(vendored.group(1)))) {
					problems.add(href.text() + " is not in " + ROOT.relativize(ASSETS));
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
		eachElement((file, element) -> {
			if (attributes(element, Set.of("hx-trigger")).anyMatch(trigger -> trigger.text().contains("from:body")) && !has(element, "hx-sync", "this:queue last")) {
				problems.add(place(file, element) + ": " + element.source().replaceAll("\\s+", " "));
			}
		});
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
		List<String> problems = new ArrayList<>();
		eachElement((file, element) -> {
			if (attributes(element, Set.of("hx-trigger")).anyMatch(trigger -> trigger.text().contains("ChannelOpened")) && has(element, "hx-swap", "outerHTML")) {
				problems.add(place(file, element) + ": " + element.source().replaceAll("\\s+", " "));
			}
		});
		assertTrue(problems.isEmpty(), "lists ChannelOpened but swaps with outerHTML, which drops the refetch waiting in the"
			+ " hx-sync queue; use hx-swap=\"outerMorph\": " + problems);
	}

	/** The shell opens the push channel once, outside every swap target, with hx-sse loaded after htmx and before hx-ui-events. */
	@Test
	void shell_opens_the_push_channel_once() {
		List<Element> scripts = shellScripts();
		int htmx = indexOf(scripts, "js/htmx/4.0.2/htmx.js");
		int sse = indexOf(scripts, "/ext/hx-sse.js");
		int uiEvents = indexOf(scripts, "js/hx-ui-events.js");
		List<String> problems = new ArrayList<>();
		List<Element> channels = templates.get(SHELL).elements()
			.filter(element -> has(element, "hx-sse:connect", "/ui-events") && element.attribute("hx-ui-events").isPresent()).toList();
		if (channels.size() != 1) {
			problems.add(channels.size() + " elements with hx-sse:connect=\"/ui-events\" and hx-ui-events, not one");
		}
		if (channels.stream().anyMatch(channel -> channel.attribute("id").map(Attribute::text).orElse("").isEmpty()
			|| channel.attribute("hx-preserve").isEmpty())) {
			problems.add("the channel element needs an id and hx-preserve, or a boosted click or a history restore"
				+ " closes its stream and opens a new one");
		}
		if (sse < 0 || sse < htmx || sse > uiEvents) problems.add("hx-sse.js must load after htmx.js and before hx-ui-events.js");
		assertTrue(problems.isEmpty(), ROOT.relativize(SHELL) + ": " + problems);
	}

	/**
	 * The extensions register when their script runs, so htmx must be there first and no script may wait for the page.
	 * htmx calls the extensions in the order they registered: error-rules stops the swap, then form-problems shows the
	 * problem.
	 */
	@Test
	void htmx_loads_before_the_extensions_and_no_script_waits() {
		List<Element> scripts = shellScripts();
		List<String> problems = new ArrayList<>();
		int previous = -1;
		for (String script : List.of("js/htmx/4.0.2/htmx.js", "js/error-rules.js", "js/form-problems.js")) {
			int index = indexOf(scripts, script);
			if (index < 0) problems.add("no <script> for ${assets.url(\"" + script + "\")}");
			else if (index < previous) problems.add(script + " loads too early");
			previous = Math.max(previous, index);
		}
		int htmx = indexOf(scripts, "js/htmx/4.0.2/htmx.js");
		browser.forEach((file, code) -> {
			if (!code.contains("htmx.registerExtension(")) return;
			String script = ASSETS.relativize(file).toString().replace('\\', '/');
			int index = indexOf(scripts, script);
			if (index < 0) problems.add(script + " registers an extension, but the shell does not load it");
			else if (index < htmx) problems.add(script + " loads before htmx");
		});
		scripts.stream()
			.filter(script -> script.attribute("defer").isPresent() || script.attribute("async").isPresent() || has(script, "type", "module"))
			.forEach(script -> problems.add(script.source() + " is deferred, async or a module"));
		assertTrue(problems.isEmpty(), ROOT.relativize(SHELL) + ": load htmx, error-rules, form-problems, then the other"
			+ " extensions, all plain <script src>: " + problems);
	}

	/** An index.html would take / from the default page. */
	@Test
	void quarkus_serves_no_index_html() {
		List<String> problems = Stream.of("app-server", "inbound-http-json-vm")
			.map(module -> ROOT.resolve(module).resolve("src/main/resources/META-INF/resources/index.html"))
			.filter(Files::exists)
			.map(path -> ROOT.relativize(path).toString())
			.toList();
		assertTrue(problems.isEmpty(), "Quarkus serves an index.html in place of the default page; delete it: " + problems);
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

	private static void eachElement(BiConsumer<Path, Element> check) {
		templates.forEach((file, template) -> template.elements().forEach(element -> check.accept(file, element)));
	}

	private static void eachElement(String name, BiConsumer<Path, Element> check) {
		templates.forEach((file, template) -> template.elements(name).forEach(element -> check.accept(file, element)));
	}

	/** An attribute can be there more than once, in the branches of an expression. */
	private static Stream<Attribute> attributes(Element element, Set<String> names) {
		return element.attributes().stream().filter(attribute -> names.contains(attribute.name()));
	}

	private static boolean has(Element element, String name, String value) {
		return attributes(element, Set.of(name)).anyMatch(attribute -> attribute.text().equals(value));
	}

	/** The Java of a value that is one <code>${...}</code> and nothing else; empty for any other value. */
	private static String onlyExpression(Attribute attribute) {
		List<String> expressions = attribute.expressions();
		return expressions.size() == 1 && attribute.text().strip().equals("${" + expressions.getFirst() + "}") ? expressions.getFirst() : "";
	}

	private static boolean isRouteUrl(Attribute attribute) {
		return attribute.text().contains("/uiroute/") || ROUTE_URL.matcher(onlyExpression(attribute)).matches();
	}

	private static String shown(Attribute attribute) {
		return attribute.name() + "=\"" + attribute.text() + "\"";
	}

	private static String place(Path file, Element element) {
		return "line " + element.line() + " of " + ROOT.relativize(file);
	}

	private static List<Element> shellScripts() {
		return templates.get(SHELL).elements("script").toList();
	}

	private static int indexOf(List<Element> scripts, String src) {
		for (int i = 0; i < scripts.size(); i++) {
			if (scripts.get(i).attribute("src").map(Attribute::text).orElse("").contains(src)) return i;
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
