package org.acme.shop.feature.example;

import java.util.List;

/** View model of the ExampleList route: every accepted example, oldest first. */
public record ExampleListVM(List<ExampleListItemVM> items) {

	static ExampleListVM of(List<Example> examples) {
		return new ExampleListVM(examples.stream().map(e -> new ExampleListItemVM(e.name(), e.count())).toList());
	}
}
