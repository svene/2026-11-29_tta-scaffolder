package org.acme.shop.feature.example;

/**
 * The example slice's domain value: what {@link ExampleHandler#accept} takes instead of raw input.
 * The validation skill puts constraints on its components and adds {@code parse()}.
 */
public record Example(String name, int count) {
}
