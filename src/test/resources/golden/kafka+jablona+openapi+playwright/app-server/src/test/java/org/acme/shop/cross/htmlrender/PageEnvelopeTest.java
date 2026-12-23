package org.acme.shop.cross.htmlrender;

import org.acme.shop.cross.htmlrender.app.UiPage;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;

/**
 * Every Page URL answers its page envelope. That the name and the parts are the page's, in order, is in the spec, which
 * the Contract test's filter holds each answer to; a new page is covered without a change here.
 */
@QuarkusTest
class PageEnvelopeTest {

	static List<String> pageUrls() {
		return Stream.of(UiPage.values()).map(UiPage::path).toList();
	}

	@ParameterizedTest
	@MethodSource("pageUrls")
	void pageUrl_answersItsPageEnvelope(String url) {
		given().accept("application/json").when().get(url).then().statusCode(200).contentType("application/json");
	}
}
