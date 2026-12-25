package org.acme.shop.cross.htmlrender;

import org.acme.shop.cross.contract.InvalidInput;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

/**
 * What the browser may not keep for a year. That it may keep the assets: {@link HtmlRenderTest}.
 * <p>
 * {@code @InvalidInput}: no spec describes static files.
 */
@QuarkusTest
@InvalidInput
class AssetCachingTest {

	/** {@code src/test/resources/META-INF/resources/own-file.txt} stands for a static file of your own: its URL stays when it changes. */
	@Test
	void aStaticFileOutsideTheAssets_isNotCachedForAYear() {
		given().when().get("/own-file.txt")
			.then().statusCode(200).header("Cache-Control", not(containsString("max-age=31536000")));
	}

	/** The asset of another version: were its 404 cached, the browser would keep it after the asset is there. */
	@Test
	void anUnknownAsset_isNotFound_andNotCached() {
		given().when().get("/assets/old/js/front.js")
			.then().statusCode(404).header("Cache-Control", nullValue());
	}
}
