package com.sap.ec.event

import com.sap.ec.recommendation.models.CartItem
import com.sap.ec.util.JsonUtil
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.time.Instant

class TrackingEventSerializationTests {

    private companion object {
        val timestamp = Instant.parse("2024-01-01T00:00:00Z")
        val cartItems = listOf(CartItem("item1", 1.0, 2.0))
    }

    @Test
    fun trackingEvents_should_survive_serialization_roundTrip() {
        listOf<SdkEvent>(
            TrackingEvent.Custom(
                id = "1",
                name = "testName",
                attributes = buildJsonObject { put("key", "value") },
                timestamp = timestamp,
                nackCount = 1
            ),
            TrackingEvent.Navigate(id = "2", timestamp = timestamp, location = "home")
        ).forEach { it.roundTrip() shouldBe it }
    }

    @Test
    fun recommendationTrackEvents_should_survive_serialization_roundTrip() {
        listOf<SdkEvent>(
            RecommendationTrackEvent.ItemView(itemId = "item", id = "1", timestamp = timestamp),
            RecommendationTrackEvent.Cart(items = cartItems, id = "2", timestamp = timestamp),
            RecommendationTrackEvent.Purchase(orderId = "order", items = cartItems, id = "3", timestamp = timestamp),
            RecommendationTrackEvent.CategoryView(categoryPath = "a>b", id = "4", timestamp = timestamp),
            RecommendationTrackEvent.Search(searchTerm = "term", id = "5", timestamp = timestamp),
            RecommendationTrackEvent.Tag(tag = "tag", attributes = mapOf("k" to "v"), id = "6", timestamp = timestamp)
        ).forEach { it.roundTrip() shouldBe it }
    }

    private fun SdkEvent.roundTrip(): SdkEvent =
        JsonUtil.json.decodeFromString<SdkEvent>(JsonUtil.json.encodeToString<SdkEvent>(this))
}
