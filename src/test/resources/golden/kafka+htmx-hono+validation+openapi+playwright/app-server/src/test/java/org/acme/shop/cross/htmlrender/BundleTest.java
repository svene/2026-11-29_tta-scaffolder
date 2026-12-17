package org.acme.shop.cross.htmlrender;

import org.acme.shop.cross.htmlrender.infra.Shell;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bundle the shell names is served, and the browser may keep it for good, since its name holds its hash. */
@QuarkusTest
class BundleTest {

    private static final Pattern BUNDLE = Pattern.compile("<script src=\"(/js/hono/hx-hono-[A-Z0-9]+\\.js)\">");

    @Test
    void bundleOfTheShell_isCachedForGood() {
        Matcher bundle = BUNDLE.matcher(Shell.html());
        assertTrue(bundle.find(), "the shell loads no " + BUNDLE);
        given()
            .when().get(bundle.group(1))
            .then().statusCode(200)
            .header("Cache-Control", is("public, immutable, max-age=31536000"));
    }

    /** The bundle of another version: were its 404 cached, the browser would keep it after the bundle is there. */
    @Test
    void unknownBundle_isNotFound_andNotCached() {
        given()
            .when().get("/js/hono/hx-hono-00000000.js")
            .then().statusCode(404)
            .header("Cache-Control", not(containsString("immutable")));
    }
}
