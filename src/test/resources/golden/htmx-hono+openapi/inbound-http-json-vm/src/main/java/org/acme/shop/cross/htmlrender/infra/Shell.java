package org.acme.shop.cross.htmlrender.infra;

import io.quarkus.runtime.LaunchMode;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The shell, {@code src/main/resources/shell/index.html}: the one HTML document of the UI, which every Page URL answers.
 * It lies outside {@code META-INF/resources}, so it has no URL of its own.
 */
public final class Shell {

    private static final String RESOURCE = "/shell/index.html";
    private static final String HTML = read();

    private Shell() {
    }

    /** Read once; in dev mode on every call, since an edit of the file restarts nothing. */
    public static String html() {
        return LaunchMode.current() == LaunchMode.DEVELOPMENT ? read() : HTML;
    }

    private static String read() {
        try (InputStream in = Shell.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("no " + RESOURCE + " on the classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
