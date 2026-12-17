package org.acme.shop.cross.htmlrender.infra;

import io.quarkus.runtime.LaunchMode;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The shell: the one HTML document of the UI, which every Page URL answers. Its source is
 * {@code src/main/shell/index.html}; {@code bundle.mjs} writes the copy read here, which names the bundle
 * {@code hx-hono-<hash>.js}. It lies outside {@code META-INF/resources}, so it has no URL of its own.
 */
public final class Shell {

    /**
     * The {@code Cache-Control} of every Page URL: a browser asks again on each load, so after a deploy it gets the shell
     * that names the new bundle.
     */
    public static final String CACHE_CONTROL = "no-cache";

    private static final String RESOURCE = "/shell/index.html";
    private static final String HTML = read();

    private Shell() {
    }

    /** Read once; in dev mode on every call, since a rebuild of the bundle restarts nothing. */
    public static String html() {
        return LaunchMode.current() == LaunchMode.DEVELOPMENT ? read() : HTML;
    }

    private static String read() {
        try (InputStream in = Shell.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("no " + RESOURCE + " on the classpath: npm run build writes it");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
