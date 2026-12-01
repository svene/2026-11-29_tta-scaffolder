package org.acme.shop.feature.example;

/**
 * The guestbook's domain value: what {@link ExampleGuestbookHandler#sign} takes instead of the raw form field.
 * The validation skill puts a constraint on its name and adds {@code parse()}.
 */
public record ExampleGuest(String name) {

    /** Strips the name. */
    public ExampleGuest {
        name = name.strip();
    }
}
