package org.acme.shop.feature.example;

/**
 * The example slice's domain value: what {@link ExampleHandler#accept} takes instead of raw input.
 * With the validation Technique, it gets constraints on its components and a {@code parse()}.
 */
public record Example(String name, int count) {
}
