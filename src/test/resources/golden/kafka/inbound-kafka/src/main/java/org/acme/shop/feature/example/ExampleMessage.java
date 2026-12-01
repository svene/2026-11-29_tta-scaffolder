package org.acme.shop.feature.example;

/** The wire shape of a message on topic "example". */
public record ExampleMessage(String name, int count) {
}
