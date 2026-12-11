package com.sap.ec.event

import com.sap.ec.recommendation.models.CartItem
import kotlinx.serialization.Serializable
import kotlin.time.Instant

sealed interface RecommendationTrackEvent : SdkEvent, OnlineSdkEvent, RecommendationEvent {
    override val type: String get() = "RecommendationTrackEvent"

    @Serializable
    data class ItemView(
        val itemId: String,
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0
    ) : RecommendationTrackEvent

    @Serializable
    data class Cart(
        val items: List<CartItem>,
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0
    ) : RecommendationTrackEvent

    @Serializable
    data class Purchase(
        val orderId: String,
        val items: List<CartItem>,
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0
    ) : RecommendationTrackEvent

    @Serializable
    data class CategoryView(
        val categoryPath: String,
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0
    ) : RecommendationTrackEvent

    @Serializable
    data class Search(
        val searchTerm: String,
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0
    ) : RecommendationTrackEvent

    @Serializable
    data class Tag(
        val tag: String,
        val attributes: Map<String, String>? = null,
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0
    ) : RecommendationTrackEvent
}
