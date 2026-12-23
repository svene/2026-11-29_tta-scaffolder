package org.acme.shop.cross.htmlrender.app;

import org.acme.shop.cross.htmlrender.infra.PageUrls;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * The Page URLs, the default page first: {@code /} answers a redirect to it. The request filter needs them before JAX-RS
 * matches a path. The source is the spec, the paths whose {@code GET} answers a page envelope; {@code PageUrlsTest}
 * compares this list with it, and the first entry with the first of {@code pages.ts}.
 */
public final class UiPageUrls {

    public static final List<String> ALL = List.of("/restaurant", "/tables", "/kitchen");

    private UiPageUrls() {
    }

    /** Hands the list to the infra side, which cannot name this class. */
    @Singleton
    static class Bean implements PageUrls {

        @Override
        public List<String> all() {
            return ALL;
        }
    }
}
