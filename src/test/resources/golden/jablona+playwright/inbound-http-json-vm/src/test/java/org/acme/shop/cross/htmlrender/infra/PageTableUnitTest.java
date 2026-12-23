package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.jablona.Html;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test of the Page table's boot check: no Quarkus and no app pages; the pages and routes are this test's own, the
 * sources are stubs. The app's real Page table is checked at boot (AppServerBootTest).
 */
class PageTableUnitTest {

	private enum Route implements UiRoute { First, Second }

	private record Page(String name, String path, String title, List<PageRoute> routes) implements UiPageDefinition {
		static Page of(String name, String path, Route... routes) {
			return new Page(name, path, name, java.util.Arrays.stream(routes).map(PageRoute::of).toList());
		}
	}

	@Test
	void aTableWhoseRoutesAreServed_passes() {
		assertThatCode(() -> PageTableCheck.check(
			List.of(Page.of("One", "/one", Route.First), Page.of("Two", "/one/two", Route.First, Route.Second)),
			List.of(serving(EnumSet.allOf(Route.class)))))
			.doesNotThrowAnyException();
	}

	@Test
	void aPageNamingARouteNoSourceServes_failsTheBoot() {
		assertThatThrownBy(() -> PageTableCheck.check(
			List.of(Page.of("One", "/one", Route.First, Route.Second)),
			List.of(serving(Set.of(Route.First)))))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("page One names route Second, served by no UiRouteSource");
	}

	@Test
	void twoPagesSharingAPath_failTheBoot() {
		assertThatThrownBy(() -> PageTableCheck.check(
			List.of(Page.of("One", "/same", Route.First), Page.of("Two", "/same", Route.Second)),
			List.of(serving(EnumSet.allOf(Route.class)))))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("pages One and Two share the path /same");
	}

	@Test
	void aPathThatIsNoPlainPageUrl_failsTheBoot() {
		assertThatThrownBy(() -> PageTableCheck.check(
			List.of(Page.of("One", "/uiroute/First", Route.First), Page.of("Two", "two", Route.First),
				Page.of("Three", "/three", new Route[0])),
			List.of(serving(EnumSet.allOf(Route.class)))))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("page One has path /uiroute/First")
			.hasMessageContaining("page Two has path two")
			.hasMessageContaining("page Three names no route");
	}

	@Test
	void anEmptyTable_failsTheBoot_forItHasNoDefaultPage() {
		assertThatThrownBy(() -> PageTableCheck.check(List.of(), List.of(serving(EnumSet.allOf(Route.class)))))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("no page; the first is the default page");
	}

	private static UiRouteSource serving(Set<Route> routes) {
		Map<Route, UiComponent<?>> table = new LinkedHashMap<>();
		routes.forEach(route -> table.put(route, new UiComponent<>(_ -> route.name(), Html::raw)));
		return () -> table;
	}
}
