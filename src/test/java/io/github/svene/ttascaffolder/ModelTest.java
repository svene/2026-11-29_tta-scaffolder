package io.github.svene.ttascaffolder;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ModelTest {

    @ParameterizedTest
    @CsvSource({"shop,shop", "My_Shop.App,my-shop-app", "_shop-,shop", "a--b,a-b", "--,app"})
    void dns_name_is_one_kubernetes_accepts(String artifactId, String expected) {
        assertEquals(expected, Model.dnsName(artifactId));
    }
}
