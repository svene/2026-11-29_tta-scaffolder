package org.acme.shop.cross.htmlrender.infra;

import io.quarkus.runtime.annotations.RegisterForReflection;

import java.util.List;

/**
 * The page envelope a Page URL answers: {@code {"page":"Tables","parts":[{"route":"TablesPage","vm":{…}}]}}. The parts are
 * the envelopes of the page's Component routes, in the order of the Page table.
 */
@RegisterForReflection
public record UiPageResponse(String page, List<UiResponse> parts) {
}
