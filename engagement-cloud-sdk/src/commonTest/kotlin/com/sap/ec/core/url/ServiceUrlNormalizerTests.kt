package com.sap.ec.core.url

import io.kotest.matchers.shouldBe
import kotlin.test.Test

class ServiceUrlNormalizerTests {

    @Test
    fun testNormalize_shouldKeepValidHttpsUrl() {
        "https://host.example.com".toNormalizedServiceUrl() shouldBe "https://host.example.com"
    }

    @Test
    fun testNormalize_shouldPrependHttps_whenSchemeMissing() {
        "host.example.com".toNormalizedServiceUrl() shouldBe "https://host.example.com"
    }

    @Test
    fun testNormalize_shouldCollapseRepeatedScheme() {
        "https://https://host.example.com".toNormalizedServiceUrl() shouldBe "https://host.example.com"
    }

    @Test
    fun testNormalize_shouldCollapseManyRepeatedSchemes() {
        "https://https://https://host.example.com".toNormalizedServiceUrl() shouldBe "https://host.example.com"
    }

    @Test
    fun testNormalize_shouldRespectHttpScheme() {
        "http://host.example.com".toNormalizedServiceUrl() shouldBe "http://host.example.com"
    }

    @Test
    fun testNormalize_shouldTrimTrailingSlashes() {
        "https://host.example.com/".toNormalizedServiceUrl() shouldBe "https://host.example.com"
    }

    @Test
    fun testNormalize_shouldPreservePath_andTrimTrailingSlash() {
        "https://https://host.example.com/path/".toNormalizedServiceUrl() shouldBe "https://host.example.com/path"
    }

    @Test
    fun testNormalize_shouldTrimSurroundingWhitespace() {
        "  host.example.com  ".toNormalizedServiceUrl() shouldBe "https://host.example.com"
    }

    @Test
    fun testNormalize_shouldReturnNull_whenBlank() {
        "   ".toNormalizedServiceUrl() shouldBe null
    }

    @Test
    fun testNormalize_shouldReturnNull_whenSchemeOnly() {
        "https://".toNormalizedServiceUrl() shouldBe null
    }
}
