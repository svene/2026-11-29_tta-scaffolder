package org.acme.shop.feature.example;

/** View model of the ExamplePage route: the whole page, composed of its two components' view models. */
public record ExamplePageVM(ExampleGuestListVM guests, ExampleSignFormVM form) {
}
